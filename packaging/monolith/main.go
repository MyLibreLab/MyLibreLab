package main

import (
	"archive/tar"
	"bytes"
	"compress/gzip"
	"crypto/sha256"
	_ "embed"
	"encoding/hex"
	"errors"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"runtime"
	"strings"
)

//go:embed payload.tar.gz
var payloadData []byte

//go:embed payload.sha256
var payloadSHA256Raw string

var appVersion = "dev"

func payloadHash() string {
	return strings.TrimSpace(payloadSHA256Raw)
}

func main() {
	hash := payloadHash()
	if len(os.Args) > 1 {
		switch os.Args[1] {
		case "--version":
			fmt.Printf("MyLibreLab %s (%s/%s) payload-sha256=%s payload-bytes=%d\n",
				appVersion, runtime.GOOS, runtime.GOARCH, hash, len(payloadData))
			os.Exit(0)
		case "--verify":
			if err := verifyEmbedded(hash); err != nil {
				fmt.Fprintf(os.Stderr, "VERIFY FAILED: %v\n", err)
				os.Exit(1)
			}
			os.Exit(0)
		case "--extract-only":
			dir, err := ensureExtracted(hash)
			if err != nil {
				reportError("MyLibreLab extraction failed", err)
				os.Exit(1)
			}
			fmt.Println(dir)
			os.Exit(0)
		}
	}

	cacheDir, err := ensureExtracted(hash)
	if err != nil {
		reportError("MyLibreLab startup failed", err)
		os.Exit(1)
	}

	code, err := launchApp(cacheDir, os.Args[1:])
	if err != nil {
		reportError("MyLibreLab launch failed", err)
		os.Exit(1)
	}
	os.Exit(code)
}

func resolveCacheDir(hash string) (string, error) {
	if custom := strings.TrimSpace(os.Getenv("MYLIBRELAB_CACHE_DIR")); custom != "" {
		return custom, nil
	}
	shortHash := hash
	if len(shortHash) > 16 {
		shortHash = shortHash[:16]
	}
	if exe, err := os.Executable(); err == nil {
		exeDir := filepath.Dir(exe)
		if _, statErr := os.Stat(filepath.Join(exeDir, ".portable")); statErr == nil {
			return filepath.Join(exeDir, ".mylibrelab-cache", shortHash), nil
		}
	}
	base, err := os.UserCacheDir()
	if err != nil || base == "" {
		base = os.TempDir()
	}
	if runtime.GOOS == "linux" {
		return filepath.Join(base, "mylibrelab", "bundle", shortHash), nil
	}
	return filepath.Join(base, "MyLibreLab", "bundle", shortHash), nil
}

func verifyEmbedded(expectedHash string) error {
	sum := sha256.Sum256(payloadData)
	actualHash := hex.EncodeToString(sum[:])
	if !strings.EqualFold(actualHash, expectedHash) {
		return fmt.Errorf("sha256 mismatch: expected %s got %s", expectedHash, actualHash)
	}

	gz, err := gzip.NewReader(bytes.NewReader(payloadData))
	if err != nil {
		return fmt.Errorf("gzip open: %w", err)
	}
	defer gz.Close()

	tr := tar.NewReader(gz)
	var entries int
	var hasJava, hasAppJar, hasAndClass, hasDriver bool
	javaRel := "runtime/bin/java"
	if runtime.GOOS == "windows" {
		javaRel = "runtime/bin/java.exe"
	}
	for {
		hdr, err := tr.Next()
		if errors.Is(err, io.EOF) {
			break
		}
		if err != nil {
			return fmt.Errorf("tar read: %w", err)
		}
		entries++
		name := filepath.ToSlash(strings.TrimPrefix(hdr.Name, "./"))
		switch {
		case name == javaRel:
			hasJava = true
		case strings.HasPrefix(name, "lib/mylibrelab-application-") && strings.HasSuffix(name, ".jar"):
			hasAppJar = true
		case name == "elements/CircuitElements/Boolean/AND/bin/AND.class":
			hasAndClass = true
		case strings.HasPrefix(name, "elements/Drivers/") && strings.HasSuffix(name, ".class"):
			hasDriver = true
		}
	}
	if !hasJava || !hasAppJar || !hasAndClass || !hasDriver {
		return fmt.Errorf("missing required payload components: java=%v appJar=%v andClass=%v driver=%v",
			hasJava, hasAppJar, hasAndClass, hasDriver)
	}
	fmt.Printf("VERIFY OK: MyLibreLab %s (%s/%s) entries=%d sha256=%s\n",
		appVersion, runtime.GOOS, runtime.GOARCH, entries, actualHash)
	return nil
}

func ensureExtracted(expectedHash string) (string, error) {
	cacheDir, err := resolveCacheDir(expectedHash)
	if err != nil {
		return "", err
	}
	readyFile := filepath.Join(cacheDir, ".ready")
	if b, err := os.ReadFile(readyFile); err == nil && strings.TrimSpace(string(b)) == expectedHash {
		return cacheDir, nil
	}

	parent := filepath.Dir(cacheDir)
	if err := os.MkdirAll(parent, 0o755); err != nil {
		return "", fmt.Errorf("mkdir cache parent: %w", err)
	}

	tmpDir, err := os.MkdirTemp(parent, ".extract-*")
	if err != nil {
		return "", fmt.Errorf("mkdir temp extract: %w", err)
	}
	cleanupTmp := true
	defer func() {
		if cleanupTmp {
			_ = os.RemoveAll(tmpDir)
		}
	}()

	hasher := sha256.New()
	tee := io.TeeReader(bytes.NewReader(payloadData), hasher)
	gz, err := gzip.NewReader(tee)
	if err != nil {
		return "", fmt.Errorf("gzip reader: %w", err)
	}
	tr := tar.NewReader(gz)

	cleanRoot := filepath.Clean(tmpDir) + string(os.PathSeparator)
	for {
		hdr, err := tr.Next()
		if errors.Is(err, io.EOF) {
			break
		}
		if err != nil {
			_ = gz.Close()
			return "", fmt.Errorf("tar next: %w", err)
		}
		rel := filepath.Clean(filepath.FromSlash(hdr.Name))
		if rel == "." || rel == "" {
			continue
		}
		if filepath.IsAbs(rel) || strings.HasPrefix(rel, ".."+string(os.PathSeparator)) || rel == ".." {
			_ = gz.Close()
			return "", fmt.Errorf("unsafe archive path: %q", hdr.Name)
		}
		dst := filepath.Join(tmpDir, rel)
		if !strings.HasPrefix(filepath.Clean(dst)+string(os.PathSeparator), cleanRoot) && filepath.Clean(dst) != filepath.Clean(tmpDir) {
			_ = gz.Close()
			return "", fmt.Errorf("path escape: %q", hdr.Name)
		}

		switch hdr.Typeflag {
		case tar.TypeDir:
			if err := os.MkdirAll(dst, 0o755); err != nil {
				_ = gz.Close()
				return "", err
			}
		case tar.TypeReg, tar.TypeRegA:
			if err := os.MkdirAll(filepath.Dir(dst), 0o755); err != nil {
				_ = gz.Close()
				return "", err
			}
			mode := os.FileMode(hdr.Mode) & 0o777
			if mode == 0 {
				mode = 0o644
			}
			f, err := os.OpenFile(dst, os.O_CREATE|os.O_WRONLY|os.O_TRUNC, mode)
			if err != nil {
				_ = gz.Close()
				return "", err
			}
			if _, err := io.Copy(f, tr); err != nil {
				_ = f.Close()
				_ = gz.Close()
				return "", err
			}
			if err := f.Close(); err != nil {
				_ = gz.Close()
				return "", err
			}
		case tar.TypeSymlink:
			linkTarget := hdr.Linkname
			if filepath.IsAbs(linkTarget) {
				_ = gz.Close()
				return "", fmt.Errorf("absolute symlink disallowed: %q -> %q", hdr.Name, linkTarget)
			}
			resolved := filepath.Clean(filepath.Join(filepath.Dir(dst), linkTarget))
			if !strings.HasPrefix(resolved+string(os.PathSeparator), cleanRoot) {
				_ = gz.Close()
				return "", fmt.Errorf("escaping symlink disallowed: %q -> %q", hdr.Name, linkTarget)
			}
			if err := os.MkdirAll(filepath.Dir(dst), 0o755); err != nil {
				_ = gz.Close()
				return "", err
			}
			if err := os.Symlink(linkTarget, dst); err != nil {
				_ = gz.Close()
				return "", err
			}
		}
	}
	if err := gz.Close(); err != nil {
		return "", fmt.Errorf("gzip close: %w", err)
	}
	// Drain any trailing bytes so the SHA-256 covers the full payload
	if _, err := io.Copy(io.Discard, tee); err != nil {
		return "", err
	}
	actualHash := hex.EncodeToString(hasher.Sum(nil))
	if !strings.EqualFold(actualHash, expectedHash) {
		return "", fmt.Errorf("payload integrity check failed: expected %s got %s", expectedHash, actualHash)
	}

	if err := os.WriteFile(filepath.Join(tmpDir, ".ready"), []byte(expectedHash+"\n"), 0o644); err != nil {
		return "", err
	}

	if err := os.Rename(tmpDir, cacheDir); err != nil {
		// Another instance may have extracted concurrently, or an old incomplete dir existed
		if b, rerr := os.ReadFile(readyFile); rerr == nil && strings.TrimSpace(string(b)) == expectedHash {
			return cacheDir, nil
		}
		_ = os.RemoveAll(cacheDir)
		if err2 := os.Rename(tmpDir, cacheDir); err2 != nil {
			return "", fmt.Errorf("install cache dir: %w", err2)
		}
	}
	cleanupTmp = false
	return cacheDir, nil
}

func buildJavaArgs(cacheDir string, userArgs []string) []string {
	args := []string{
		"--add-exports=java.desktop/com.sun.java.swing=ALL-UNNAMED",
		"--add-opens=java.desktop/javax.swing=ALL-UNNAMED",
		"--add-opens=java.desktop/sun.awt=ALL-UNNAMED",
		"-Ddarklaf.useBufferedRepaintManager=true",
		"-Dmylibrelab.elements=" + filepath.Join(cacheDir, "elements"),
		"-Dmylibrelab.home=" + cacheDir,
	}
	if runtime.GOOS == "darwin" {
		args = append(args, "-Xdock:name=MyLibreLab")
		// There is no application bundle and therefore no Info.plist: follow the light/dark setting of the system.
		args = append(args, "-Dapple.awt.application.appearance=system")
		icns := filepath.Join(cacheDir, "MyLibreLab.icns")
		if _, err := os.Stat(icns); err == nil {
			args = append(args, "-Xdock:icon="+icns)
		}
	}
	args = append(args,
		"-cp", filepath.Join(cacheDir, "lib", "*"),
		"com.github.mylibrelab.MyLibreLab",
	)
	args = append(args, userArgs...)
	return args
}

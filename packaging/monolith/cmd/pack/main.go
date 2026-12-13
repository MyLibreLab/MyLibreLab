package main

import (
	"archive/tar"
	"compress/gzip"
	"crypto/sha256"
	"encoding/hex"
	"flag"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"sort"
	"strings"
)

func main() {
	srcDir := flag.String("src", "", "Source portable directory containing runtime/, lib/, elements/")
	outTar := flag.String("out", "", "Output payload.tar.gz path")
	outSha := flag.String("sha", "", "Output payload.sha256 path")
	icns := flag.String("icns", "", "Optional macOS .icns file to include at root as MyLibreLab.icns")
	flag.Parse()

	if *srcDir == "" || *outTar == "" || *outSha == "" {
		fmt.Fprintln(os.Stderr, "usage: pack -src <dir> -out <payload.tar.gz> -sha <payload.sha256> [-icns <app.icns>]")
		os.Exit(2)
	}

	if err := pack(*srcDir, *outTar, *outSha, *icns); err != nil {
		fmt.Fprintf(os.Stderr, "pack failed: %v\n", err)
		os.Exit(1)
	}
}

func pack(srcDir, outTar, outSha, icnsPath string) error {
	type item struct {
		abs string
		rel string
		inf os.FileInfo
	}
	var items []item

	for _, sub := range []string{"runtime", "lib", "elements"} {
		root := filepath.Join(srcDir, sub)
		if _, err := os.Stat(root); err != nil {
			return fmt.Errorf("missing required directory %s: %w", root, err)
		}
		err := filepath.Walk(root, func(p string, info os.FileInfo, walkErr error) error {
			if walkErr != nil {
				return walkErr
			}
			rel, err := filepath.Rel(srcDir, p)
			if err != nil {
				return err
			}
			rel = filepath.ToSlash(rel)
			// Skip legacy Windows batch files inside elements/
			if strings.HasSuffix(strings.ToLower(rel), ".bat") {
				return nil
			}
			items = append(items, item{abs: p, rel: rel, inf: info})
			return nil
		})
		if err != nil {
			return err
		}
	}

	sort.Slice(items, func(i, j int) bool { return items[i].rel < items[j].rel })

	f, err := os.Create(outTar)
	if err != nil {
		return err
	}
	hasher := sha256.New()
	mw := io.MultiWriter(f, hasher)
	gz, err := gzip.NewWriterLevel(mw, gzip.DefaultCompression)
	if err != nil {
		_ = f.Close()
		return err
	}
	tw := tar.NewWriter(gz)

	addFile := func(abs, rel string, info os.FileInfo) error {
		if info.Mode()&os.ModeSymlink != 0 {
			target, err := os.Readlink(abs)
			if err != nil {
				return err
			}
			hdr := &tar.Header{
				Name:     rel,
				Typeflag: tar.TypeSymlink,
				Linkname: target,
				Mode:     0o777,
			}
			return tw.WriteHeader(hdr)
		}
		if info.IsDir() {
			return tw.WriteHeader(&tar.Header{
				Name:     rel + "/",
				Typeflag: tar.TypeDir,
				Mode:     0o755,
			})
		}
		mode := int64(0o644)
		if info.Mode()&0o111 != 0 ||
			strings.HasPrefix(rel, "runtime/bin/") ||
			strings.HasSuffix(rel, "/jspawnhelper") ||
			strings.HasSuffix(rel, ".so") ||
			strings.HasSuffix(rel, ".dylib") ||
			strings.HasSuffix(rel, ".dll") ||
			strings.HasSuffix(rel, ".exe") {
			mode = 0o755
		}
		hdr := &tar.Header{
			Name:     rel,
			Typeflag: tar.TypeReg,
			Size:     info.Size(),
			Mode:     mode,
		}
		if err := tw.WriteHeader(hdr); err != nil {
			return err
		}
		in, err := os.Open(abs)
		if err != nil {
			return err
		}
		_, err = io.Copy(tw, in)
		_ = in.Close()
		return err
	}

	for _, it := range items {
		if err := addFile(it.abs, it.rel, it.inf); err != nil {
			_ = tw.Close()
			_ = gz.Close()
			_ = f.Close()
			return err
		}
	}

	if icnsPath != "" {
		info, err := os.Stat(icnsPath)
		if err != nil {
			_ = tw.Close()
			_ = gz.Close()
			_ = f.Close()
			return fmt.Errorf("stat icns: %w", err)
		}
		if err := addFile(icnsPath, "MyLibreLab.icns", info); err != nil {
			_ = tw.Close()
			_ = gz.Close()
			_ = f.Close()
			return err
		}
	}

	if err := tw.Close(); err != nil {
		_ = gz.Close()
		_ = f.Close()
		return err
	}
	if err := gz.Close(); err != nil {
		_ = f.Close()
		return err
	}
	if err := f.Close(); err != nil {
		return err
	}

	sum := hex.EncodeToString(hasher.Sum(nil))
	if err := os.WriteFile(outSha, []byte(sum+"\n"), 0o644); err != nil {
		return err
	}
	st, _ := os.Stat(outTar)
	fmt.Printf("Packed %d entries -> %s (%.2f MB) sha256=%s\n", len(items), outTar, float64(st.Size())/(1024*1024), sum)
	return nil
}

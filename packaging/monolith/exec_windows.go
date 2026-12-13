//go:build windows

package main

import (
	"errors"
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"syscall"
	"unsafe"
)

func launchApp(cacheDir string, userArgs []string) (int, error) {
	javaBin := filepath.Join(cacheDir, "runtime", "bin", "javaw.exe")
	if _, err := os.Stat(javaBin); err != nil {
		javaBin = filepath.Join(cacheDir, "runtime", "bin", "java.exe")
	}
	cmd := exec.Command(javaBin, buildJavaArgs(cacheDir, userArgs)...)
	cmd.Stdin = os.Stdin
	cmd.Stdout = os.Stdout
	cmd.Stderr = os.Stderr
	cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true}
	if err := cmd.Run(); err != nil {
		var exitErr *exec.ExitError
		if errors.As(err, &exitErr) {
			return exitErr.ExitCode(), nil
		}
		return 1, err
	}
	return 0, nil
}

func reportError(title string, err error) {
	msg := fmt.Sprintf("%s: %v", title, err)
	fmt.Fprintln(os.Stderr, msg)
	// Show a native dialog if launched by double-click (best-effort)
	if os.Getenv("CI") != "" || os.Getenv("MYLIBRELAB_HEADLESS") != "" {
		return
	}
	user32 := syscall.NewLazyDLL("user32.dll")
	mb := user32.NewProc("MessageBoxW")
	tPtr, _ := syscall.UTF16PtrFromString(title)
	mPtr, _ := syscall.UTF16PtrFromString(msg)
	const mbIconError = 0x00000010
	_, _, _ = mb.Call(0, uintptr(unsafe.Pointer(mPtr)), uintptr(unsafe.Pointer(tPtr)), mbIconError)
}

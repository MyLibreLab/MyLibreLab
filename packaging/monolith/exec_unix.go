//go:build !windows

package main

import (
	"fmt"
	"os"
	"path/filepath"
	"syscall"
)

func launchApp(cacheDir string, userArgs []string) (int, error) {
	javaBin := filepath.Join(cacheDir, "runtime", "bin", "java")
	argv := append([]string{javaBin}, buildJavaArgs(cacheDir, userArgs)...)
	if err := syscall.Exec(javaBin, argv, os.Environ()); err != nil {
		return 1, fmt.Errorf("exec %s: %w", javaBin, err)
	}
	return 0, nil
}

func reportError(title string, err error) {
	fmt.Fprintf(os.Stderr, "%s: %v\n", title, err)
}

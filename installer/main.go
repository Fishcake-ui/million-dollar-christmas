// Million Dollar Christmas: one-click installer.
//
// This small program does exactly what install.bat does, and nothing else:
//  1. Gets the official Minecraft Launcher from Mojang if it is not installed yet (Windows only).
//  2. Adds Fabric Loader 0.20.1 for Minecraft 26.4.1 to the launcher.
//  3. Copies the mod and Fabric API into their own game folder (other Minecraft setups are not touched).
//  4. Copies the "Million Dollar Christmas" map (an older copy is kept as a backup).
//  5. Adds a "Million Dollar Christmas" profile to the launcher.
//
// Everything it copies is packed inside the program itself (the file payload.zip, added when it is built).
// It only writes inside the Minecraft folder, it does not need administrator rights, and the only thing
// it ever downloads is Mojang's own launcher installer.
//
// Build it yourself (needs Go 1.22 or newer):
//
//	put the pack's "files" folder into payload.zip, then
//	GOOS=windows GOARCH=amd64 go build -o MillionDollarChristmas-Setup.exe .
package main

import (
	"archive/zip"
	"bufio"
	"bytes"
	_ "embed"
	"encoding/base64"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"time"
)

// ---------------- settings you can change ----------------
const (
	modVersion    = "1.2.0"
	mcVersion     = "26.4.1"
	loaderVersion = "0.20.1"
	mapName       = "Million Dollar Christmas"
	profileName   = "Million Dollar Christmas"
	launcherURL   = "https://launcher.mojang.com/download/MinecraftInstaller.exe"
	javaArgs      = "-Xmx4G -XX:+UnlockExperimentalVMOptions -XX:+UseG1GC -XX:G1NewSizePercent=20 -XX:G1ReservePercent=20 -XX:MaxGCPauseMillis=50 -XX:G1HeapRegionSize=32M"
)

// ---------------------------------------------------------

//go:embed payload.zip
var payload []byte

// quiet = true means: never wait for a key press (used when testing the installer).
var quiet = false

func main() {
	skipLauncher := false
	for _, arg := range os.Args[1:] {
		switch arg {
		case "--quiet":
			quiet = true
		case "--no-launcher":
			skipLauncher = true
		default:
			fmt.Println("Unknown option:", arg)
			fmt.Println("Options: --quiet (do not wait for key presses), --no-launcher (do not download the Minecraft Launcher)")
			os.Exit(1)
		}
	}
	fmt.Println("Million Dollar Christmas installer, version", modVersion)
	fmt.Println("Made by Fishcake #84134")
	if err := install(skipLauncher); err != nil {
		fmt.Println()
		fmt.Println("ERROR:", err)
		fmt.Println("Nothing outside the Minecraft folder was changed. Close Minecraft and the launcher, then run this again.")
		pause("Press Enter to close.")
		os.Exit(1)
	}
	pause("Press Enter to close.")
}

func pause(text string) {
	if quiet {
		return
	}
	fmt.Println()
	fmt.Print(text + " ")
	bufio.NewReader(os.Stdin).ReadString('\n')
}

func step(n int, text string) {
	fmt.Printf("\n==> Step %d of 5: %s\n", n, text)
}

// minecraftDir finds the launcher's data folder. MILLIONXMAS_MC_DIR overrides it (used for testing).
func minecraftDir() (string, error) {
	if dir := os.Getenv("MILLIONXMAS_MC_DIR"); dir != "" {
		return dir, nil
	}
	if runtime.GOOS == "windows" {
		appData := os.Getenv("APPDATA")
		if appData == "" {
			return "", errors.New("the APPDATA folder could not be found")
		}
		return filepath.Join(appData, ".minecraft"), nil
	}
	home, err := os.UserHomeDir()
	if err != nil {
		return "", err
	}
	if runtime.GOOS == "darwin" {
		return filepath.Join(home, "Library", "Application Support", "minecraft"), nil
	}
	return filepath.Join(home, ".minecraft"), nil
}

func exists(path string) bool {
	_, err := os.Stat(path)
	return err == nil
}

func install(skipLauncher bool) error {
	files, err := zip.NewReader(bytes.NewReader(payload), int64(len(payload)))
	if err != nil {
		return fmt.Errorf("the files packed inside this installer could not be read: %w", err)
	}
	mcDir, err := minecraftDir()
	if err != nil {
		return err
	}
	gameDir := filepath.Join(mcDir, "millionxmas")
	profileID := "fabric-loader-" + loaderVersion + "-" + mcVersion

	// ---- 1. the Minecraft Launcher ----
	step(1, "Minecraft Launcher")
	haveLauncher := exists(filepath.Join(mcDir, "launcher_profiles.json")) || exists(filepath.Join(mcDir, "launcher_profiles_microsoft_store.json"))
	if haveLauncher {
		fmt.Println("    Found the launcher's data folder:", mcDir)
	} else if skipLauncher || runtime.GOOS != "windows" {
		fmt.Println("    No Minecraft Launcher data found. Install the launcher from https://www.minecraft.net/download")
		fmt.Println("    The mod is set up anyway, ready for when the launcher is installed.")
	} else {
		fmt.Println("    No Minecraft Launcher found. Downloading the official installer from Mojang...")
		fmt.Println("   ", launcherURL)
		installer := filepath.Join(os.TempDir(), "MinecraftInstaller.exe")
		if err := download(launcherURL, installer); err != nil {
			fmt.Println("    The download failed:", err)
			fmt.Println("    Install the launcher by hand from https://www.minecraft.net/download (the mod is set up anyway).")
		} else if err := exec.Command(installer).Start(); err != nil {
			fmt.Println("    The installer could not be started:", err)
			fmt.Println("    Run this file yourself:", installer)
		} else {
			fmt.Println("    The Minecraft installer has started. Finish it, open the launcher, sign in once, then close the launcher.")
			pause("When that is done, press Enter here to carry on.")
		}
	}
	for _, dir := range []string{filepath.Join(mcDir, "versions", profileID), filepath.Join(gameDir, "mods"), filepath.Join(gameDir, "saves")} {
		if err := os.MkdirAll(dir, 0o755); err != nil {
			return err
		}
	}

	// ---- 2. Fabric Loader ----
	step(2, "Fabric Loader "+loaderVersion+" for Minecraft "+mcVersion)
	if err := extractOne(files, "files/"+profileID+".json", filepath.Join(mcDir, "versions", profileID, profileID+".json")); err != nil {
		return err
	}
	fmt.Println("    Added version " + profileID + ". The launcher downloads the rest the first time you press Play.")

	// ---- 3. the mod and Fabric API ----
	step(3, "the mod")
	modsDir := filepath.Join(gameDir, "mods")
	for _, pattern := range []string{"million-dollar-christmas-*.jar", "fabric-api-*.jar"} {
		old, _ := filepath.Glob(filepath.Join(modsDir, pattern))
		for _, path := range old {
			os.Remove(path) // an older copy of these two files, about to be replaced
		}
	}
	copied := 0
	for _, f := range files.File {
		name := strings.TrimPrefix(f.Name, "files/")
		if strings.HasSuffix(name, ".jar") && !strings.Contains(name, "/") {
			if err := extractFile(f, filepath.Join(modsDir, name)); err != nil {
				return err
			}
			copied++
		}
	}
	if copied != 2 {
		return fmt.Errorf("expected 2 mod files inside the installer, found %d", copied)
	}
	fmt.Println("    Mods folder:", modsDir)

	// ---- 4. the map ----
	step(4, "the map")
	mapDest := filepath.Join(gameDir, "saves", mapName)
	copyMap := true
	if exists(mapDest) {
		have, _ := os.ReadFile(filepath.Join(mapDest, "mod_version.txt"))
		if strings.TrimSpace(string(have)) == modVersion {
			copyMap = false
			fmt.Println("    You already have this map, so your progress is kept.")
			fmt.Println("    To start over, delete or rename this folder and run the installer again:")
			fmt.Println("   ", mapDest)
		} else {
			backup := mapDest + " (old version backup " + time.Now().Format("2006-01-02_150405") + ")"
			if err := os.Rename(mapDest, backup); err != nil {
				return fmt.Errorf("the old map could not be put aside (is Minecraft still open?): %w", err)
			}
			fmt.Println("    Your map was from an older version of the mod. It is kept as:")
			fmt.Println("   ", backup)
		}
	}
	if copyMap {
		prefix := "files/map/" + mapName + "/"
		count := 0
		for _, f := range files.File {
			if !strings.HasPrefix(f.Name, prefix) {
				continue
			}
			rel := strings.TrimPrefix(f.Name, prefix)
			if rel == "" {
				continue
			}
			target, err := safeJoin(mapDest, rel)
			if err != nil {
				return err
			}
			if f.FileInfo().IsDir() {
				if err := os.MkdirAll(target, 0o755); err != nil {
					return err
				}
				continue
			}
			if err := extractFile(f, target); err != nil {
				return err
			}
			count++
		}
		if count == 0 {
			return errors.New("the map is missing from the installer")
		}
		fmt.Printf("    Map copied to: %s (%d files)\n", mapDest, count)
	}

	// ---- 5. the launcher profile ----
	step(5, "launcher profile")
	icon, err := readOne(files, "files/icon.png")
	if err != nil {
		return err
	}
	if err := addProfile(mcDir, gameDir, profileID, icon); err != nil {
		fmt.Println("    The launcher profile could not be added:", err)
		fmt.Println("    The mod, Fabric and the map ARE installed. In the launcher, make a new installation yourself:")
		fmt.Println("    version \"" + profileID + "\", game directory:")
		fmt.Println("   ", gameDir)
	}

	fmt.Println()
	fmt.Println("==> All done.")
	fmt.Println("    How to play:")
	fmt.Println("      1. Open the Minecraft Launcher and log in with your Microsoft account.")
	fmt.Println("      2. Next to the Play button, pick the profile \"" + profileName + "\".")
	fmt.Println("      3. Press Play. The first start downloads the game, so it takes a while.")
	fmt.Println("      4. Singleplayer, then \"" + mapName + "\".")
	return nil
}

// addProfile adds (or replaces) the "millionxmas" entry in the launcher's profile list.
// Everything else in the file is kept. A safety copy with the ending .bak is written first.
func addProfile(mcDir, gameDir, profileID string, icon []byte) error {
	now := time.Now().UTC().Format("2006-01-02T15:04:05.000Z")
	entry := map[string]any{
		"created": now, "lastUsed": now, "name": profileName, "type": "custom",
		"lastVersionId": profileID, "gameDir": gameDir,
		"icon":     "data:image/png;base64," + base64.StdEncoding.EncodeToString(icon),
		"javaArgs": javaArgs,
	}
	// The launcher keeps its profiles in one of these two files (the second one is used by the Microsoft Store launcher).
	candidates := []string{filepath.Join(mcDir, "launcher_profiles.json"), filepath.Join(mcDir, "launcher_profiles_microsoft_store.json")}
	var targets []string
	for _, path := range candidates {
		if exists(path) {
			targets = append(targets, path)
		}
	}
	if len(targets) == 0 {
		if err := os.WriteFile(candidates[0], []byte(`{"profiles":{},"settings":{},"version":3}`), 0o644); err != nil {
			return err
		}
		targets = []string{candidates[0]}
	}
	for _, path := range targets {
		raw, err := os.ReadFile(path)
		if err != nil {
			return err
		}
		if err := os.WriteFile(path+".bak", raw, 0o644); err != nil {
			return err
		}
		var data map[string]any
		decoder := json.NewDecoder(bytes.NewReader(bytes.TrimPrefix(raw, []byte("\xef\xbb\xbf"))))
		decoder.UseNumber() // keeps every number in the file exactly as it was
		if err := decoder.Decode(&data); err != nil {
			return fmt.Errorf("%s is not a file this installer understands: %w", path, err)
		}
		profiles, ok := data["profiles"].(map[string]any)
		if !ok {
			profiles = map[string]any{}
			data["profiles"] = profiles
		}
		profiles["millionxmas"] = entry
		out, err := json.MarshalIndent(data, "", "  ")
		if err != nil {
			return err
		}
		if err := os.WriteFile(path, out, 0o644); err != nil {
			return err
		}
		fmt.Println("    Profile \"" + profileName + "\" added to " + path)
	}
	return nil
}

// ---------------- small helpers ----------------

func findFile(files *zip.Reader, name string) (*zip.File, error) {
	for _, f := range files.File {
		if f.Name == name {
			return f, nil
		}
	}
	return nil, fmt.Errorf("%s is missing from the installer", name)
}

func readOne(files *zip.Reader, name string) ([]byte, error) {
	f, err := findFile(files, name)
	if err != nil {
		return nil, err
	}
	in, err := f.Open()
	if err != nil {
		return nil, err
	}
	defer in.Close()
	return io.ReadAll(in)
}

func extractOne(files *zip.Reader, name, target string) error {
	f, err := findFile(files, name)
	if err != nil {
		return err
	}
	return extractFile(f, target)
}

func extractFile(f *zip.File, target string) error {
	if err := os.MkdirAll(filepath.Dir(target), 0o755); err != nil {
		return err
	}
	in, err := f.Open()
	if err != nil {
		return err
	}
	defer in.Close()
	out, err := os.Create(target)
	if err != nil {
		return fmt.Errorf("a file could not be written (is Minecraft still open?): %w", err)
	}
	if _, err := io.Copy(out, in); err != nil {
		out.Close()
		return err
	}
	return out.Close()
}

// safeJoin joins a folder and a path from the packed files, and refuses anything that would land outside the folder.
func safeJoin(base, rel string) (string, error) {
	target := filepath.Join(base, filepath.FromSlash(rel))
	if target != base && !strings.HasPrefix(target, base+string(os.PathSeparator)) {
		return "", fmt.Errorf("unsafe path inside the installer: %s", rel)
	}
	return target, nil
}

func download(url, target string) error {
	client := &http.Client{Timeout: 10 * time.Minute}
	resp, err := client.Get(url)
	if err != nil {
		return err
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return fmt.Errorf("the server answered %s", resp.Status)
	}
	out, err := os.Create(target)
	if err != nil {
		return err
	}
	if _, err := io.Copy(out, resp.Body); err != nil {
		out.Close()
		return err
	}
	return out.Close()
}

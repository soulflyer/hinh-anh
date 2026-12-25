# Hình Ảnh
![Hình Ảnh](resources/anh-small.png)
Hình Ảnh is a photo management program designed to make sorting and searching as easy as possible. Keywords can be added with the minimum number of keystrokes, or clicks if you still prefer to use a mouse. Writeable IPTC fields can be filled easily and those displayed can be customised to match the fields that you use in your workflow.

## Use

Hinh Anh is designed to be used from the keyboard. By default there is very little on display that isn't necessary for a keyboard driven app. This gives a very clean, non-distracting look. To start with it may be best to turn on the extra displays until the shortcuts all become familiar.

### Projects Screen
This is the project screen. Projects can be selected from the tree on the left. This is for browsing and rating a photo shoot.

![Project Screen](docs/screenshots/projects.png?raw=true) 

### Details Screen
The full details, EXIF and IPTC, for each picture are displayed here. Captions, Titles and keywords can be added here, although the dedicated keywording screen will allow much faster keywording.

![Details Screen](docs/screenshots/details.png?raw=true) 

### Keywording Screen
The top half of the left panel is the keyword set currently in use. Down the left hand edge are the keyword shortcuts. Pressing one of these will add the keyword to all selected photos allowing for fast keywording of multiple shots.

The bottom half of the left panel contains the stored keyword sets. These can be switched in and out with a single keypress.

![Keywording Screen](docs/screenshots/keywording.png?raw=true) 

### Keyword Screen

This is where the keyword heirarchy is created and maintained. Any keywords applied to a photo that don't already appear in the keyword heirarchy will appear in `Orphaned Keywords` where they can be moved into the correct place. Alternatively they can be created here before applying to photos.

![Keyword Screen](docs/screenshots/keywords.png?raw=true) 

### Shortcut keys
At the moment these are hardcoded, although it's fairly easy to change that if you are prepared to edit the source. They are all in `src_front/anh_front/keys/keys.cljs`. Making these configureable is on the to-do list.

### General
key  | action
----:|:-----------
/    | switch between left and right panels
F1   | show/hide the right-hand help panel
q    | switch left panel between the various screens

### Pictures
key         |  action
---:        |:---
up/down     | basic navigation
left/right  |
return      | Switch to and from single pic display
1,2,3,4,5,0 | Apply rating to focused pic
option *n*  | Only show pics rated *n* or greater

### Projects
key     | action
---:    |:---
up/down | next/previous folder or project
right   | open folder
left    | close folder or go up to enclosing folder

### Keywords
key     | action
---:    |:---
up/down | next/previous keyword
right   | open parent keyword
left    | close parent keyword or go up to parent
b       | toggle show all or only best pic for a keyword
\-      | delete keyword
\+      | add keyword
m       | move keyword to a different parent
M       | merge keyword
r       | rename keyword
s       | set focussed pic as best for that keyword
o       | add orphan keywords (keywords found in pics but not in the keyword tree, or keywords in the tree but with no parents)
p       | purge keywords that are not used in any pics (parent keywords excluded)
esc     | cancel any of the keyword edit functions

### Keywording
key         | action
---         |---
asdfg zxcvb | add keyword to focused or selected pics
u           | show buttons for all currently used keywords
hjkl; nmiop | switch to specified key set

Keywording shortcuts work while either the left or right panel is focused
whenever the Keywording screen is shown on the left. Picture navigation,
selection, display rotation and rating keys keep priority on the right panel;
Return rotates the picture display there instead of closing popovers.


## Installation

Hinh Anh requires the backend program [photo-api](https://github.com/soulflyer/photo-api), which provides the SQLite photo database.

### Starting the API

Hình Ảnh starts photo-api itself and stops it on exit, so normal use is a
single command. The launcher jar is expected at
`launcher/target/uberjar/photo-api.jar`; build it with `lein uberjar` in the
`launcher` directory. The launcher depends on
`[com.github.soulflyer/photo-api "0.2.0"]` from Clojars and delegates to
`photo-api.core/-main`.

- `PHOTO_API_JAR=/path/to/photo-api.jar` overrides the jar location.
- `JAVA_BIN=/path/to/java` overrides the JVM command.
- If a healthy photo-api is already listening on port 31001, it is reused and
  left running when Hình Ảnh exits.
- `ANH_NO_API=1` stops Hình Ảnh from starting or checking the API at all, for
  example when running it from a REPL on the development port.

If the API cannot be started, the UI still opens with a banner explaining why
and showing the log file that received the server's output. A packaged app
bundles `photo-api.jar` and its own Java runtime.

### Installing the desktop app

Build the package on the platform it runs on, then install it like any other
desktop app.

On Linux, `bin/package-app linux` produces
`dist/hinh-anh-<version>-<arch>.AppImage` and
`dist/hinh-anh_<version>_<arch>.deb` for the build host's architecture; for
x86-64 these are `dist/hinh-anh-<version>-x86_64.AppImage` and
`dist/hinh-anh_<version>_amd64.deb`. To install the Debian package:

        sudo apt install ./dist/hinh-anh_*_amd64.deb

or run the AppImage directly. The `.deb` adds a normal "Hình Ảnh" entry in the
desktop application menu; the AppImage embeds a desktop file and icon for
integration tools. Both include the bundled photo-api and Java runtime.

On an Apple Silicon Mac, build the arm64 DMG on that Mac:

        bin/package-app mac

then open `dist/hinh-anh-<version>-arm64.dmg` and drag "Hình Ảnh" into
Applications. The build is unsigned: on first launch, right-click the app and
choose **Open**. If macOS still quarantines it, remove the attribute with
`xattr -dr com.apple.quarantine "/Applications/Hình Ảnh.app"`.

### Building the installers

Prerequisites: Leiningen, Node/npm, and network access to resolve the
launcher's Clojars dependencies (cached after the first build). Build the
launcher jar once (or whenever the `photo-api` version changes):

        cd ~/Code/Clojure/hinh-anh/launcher
        lein uberjar

This writes `launcher/target/uberjar/photo-api.jar`, which `hinh-anh` finds by
default. `bin/package-app` also builds the launcher automatically. Set
`PHOTO_API_JAR=/path/to/photo-api.jar` to bundle a different jar.

Then build the desktop packages from the `hinh-anh` checkout:

        cd ~/Code/Clojure/hinh-anh
        npm install
        lein test
        bin/package-app

`bin/package-app` defaults to the host platform and can also be given `linux`
or `mac` explicitly. Linux packages must be built on Linux, and the Apple
Silicon DMG must be built on macOS. The script builds the production
ClojureScript bundles, downloads a Temurin JRE (cached under
`build/cache/jre/`), and places `photo-api.jar` and the runtime in the app's
`resources/`. Packaged builds therefore do not need Java or photo-api
installed separately; `JAVA_BIN` and `PHOTO_API_JAR` can still override them.

Pass `--skip-ui-build` to reuse existing `app/prod/js/` production bundles,
for example after running `lein cljsbuild once prod-main prod-front` or
`lein rebuild`. Generated `build/` and `dist/` output is ignored by git.

### Publishing a release

For a GitHub release, set the release version in `project.clj` (removing any
`-SNAPSHOT` suffix), run the tests, and commit and tag the release. Build the
Linux packages on Linux and the Apple Silicon DMG on macOS:

        # Linux
        bin/package-app linux
        # dist/hinh-anh-<version>-x86_64.AppImage
        # dist/hinh-anh_<version>_amd64.deb

        # macOS (Apple Silicon)
        bin/package-app mac
        # dist/hinh-anh-<version>-arm64.dmg

Attach the artifacts to a GitHub Release, for example:

        gh release create v<version> \
          dist/hinh-anh-<version>-x86_64.AppImage \
          dist/hinh-anh_<version>_amd64.deb \
          dist/hinh-anh-<version>-arm64.dmg \
          --title "Hình Ảnh <version>" --notes "Release <version>"

Each installer contains the launcher-based `photo-api.jar` and its own Java
runtime, so users do not need Java or a separate `photo-api` installation.
The Apple Silicon DMG must be built on macOS; Linux cannot cross-build it.

The default local photo folders resolve at runtime from the current user's
home directory as `~/Pictures/Published/{fullsize,medium,large}`; the API
database remains `~/Pictures/photos.db`.

### Shared database snapshots

On machines using the same synced snapshot folder, Hình Ảnh moves the photo
database through one shared snapshot instead of syncing the live SQLite file:

    ~/Documents/org-mode/photos-latest.db

The live database stays at `~/Pictures/photos.db`. On startup, before
`photo-api` is launched, Hình Ảnh restores the shared snapshot when it is new;
if this machine has unsaved work, conflict copies exist, or the file changed
unexpectedly, a dialog asks which database to use. On shutdown it stops
`photo-api` and writes a fresh snapshot atomically.

- `ANH_SNAPSHOT_PATH` overrides the shared snapshot path.
- `ANH_DATABASE_PATH` overrides the live database path used for both
  `photo-api` and snapshot/restore operations.
- `ANH_NO_SNAPSHOT=1` disables loading and saving snapshots.
- Closing the last window quits the app on every platform, including macOS,
  so the snapshot is written on every normal quit.
- Snapshot sync is skipped when `ANH_NO_API=1` or when Hình Ảnh reuses an
  already-running `photo-api` on port 31001.

Use Unison (or another file syncer) to sync the snapshot file between
machines. Quit Hình Ảnh on one machine and let the sync finish before opening
it on the other. If both machines wrote different snapshots, Unison reports a
conflict; choosing one side discards the other unless Unison backups are
enabled. Hình Ảnh protects against a subtler case: if the shared snapshot
changes while this app is open, it leaves the shared file untouched and saves
this session as `photos-latest.conflict-<hostname>-<timestamp>.db` beside it,
then asks which copy to use on the next start.

Before restoring, Hình Ảnh keeps the replaced live database as
`~/Pictures/photos.db.previous`. The snapshot itself is created with
`VACUUM INTO`, verified with `PRAGMA integrity_check`, and contains metadata
identifying the writing machine and time.

### Local and online photos

The "Photo source" preference controls where pictures are read from:

- **Local only** (default) – the published folders on disk, as before.
- **Automatic** – use a local copy when it exists, otherwise the online copy.
- **Online only** – always the online copy.

Online photos live at
`https://soulflyer.co.uk/photos/<small|medium|large>/<year>/<month>/<project>/<photo>.jpg`
(the address is configurable). There is no online `fullsize`, so "view
masters" shows the `large` copy. The grid requests the `small` copy by default;
switch "Online grid size" to `medium` for sharper cells.

Automatic mode checks for local files through a small Electron preload. When
the front end runs outside Electron (for example through figwheel in a
browser), it starts with the local URLs and falls back online if they fail to
load.

### Public static gallery

A read-only public gallery can be built as a static site in `gallery/`; it
needs no API process or server-side code. The export excludes `People`,
`Taken by` and `22 West View`, and only publishes photos rated 3 or higher.

1. Export the gallery data from the photo database:

        cd ~/Code/Clojure/photo-api
        lein public-export -- \
          --db ~/Pictures/photos.db \
          --out ~/Code/Clojure/hinh-anh/gallery/data \
          --policy resources/public-policy.edn

2. Build the viewer assets (run again whenever the viewer code or exported
   data changes):

        cd ~/Code/Clojure/hinh-anh
        lein build-gallery

   This also writes `gallery/js/file-data.js`, a JavaScript wrapper around the
   exported JSON, so `gallery/index.html` can be opened directly from disk.
   Browsers block XHR to `file://` URLs, so the viewer uses this bundle in that
   case. Serving over HTTP is still the recommended way to preview the gallery.

3. Serve the project directory locally and open
   `http://127.0.0.1:8000/gallery/`:

        python3 -m http.server 8000 --bind 127.0.0.1

`gallery/data/` is regenerated by each export. Upload the contents of
`gallery/` when publishing to `https://soulflyer.co.uk/gallery/` (keep the
trailing slash so the relative `data/` URLs resolve). Upload is deferred until
the host path is set up.

## Prerequisites

Hình Ảnh makes some assumptions about the way photos are arranged.

### Filenames and directory names have NO SPACES. 
There is no intention to change this. ever. However detection and warning will hopefully feature soon. Maybe even semi automatic correction. Currently there is no protection, so please check before trying to run Hình Ảnh.

### Photos are stored in a 3 level directory heirarchy
ie year/month/project/photo This arrangement is duplicated for various sizes of photos. The year/month/project/version part being the last part of the path. My arrangement looks like this:

    /photos/masters/yr/mm/pr/
    /photos/fullsize/yr/mm/pr/
    /photos/large/yr/mm/pr/
    /photos/medium/yr/mm/pr/
    /photos/small/yr/mm/pr/
    /photos/thumbs/yr/mm/pr/
    
It isn't necessary to have all these directories, and the first part of the path can be whatever you like, but the last part of each must be yr/mm/pr/pic. Checkout the preferences section for details about setting these. 

The fullsize directory contains my edited photos and the others are all automatically generated (and watermarked) from that using a simple shell script that you can find [here](https://github.com/soulflyer/publish) and the program to specify the watermark size and position is [here](https://github.com/soulflyer/Watermarker) although you are probably better off waiting for this functionality to be incorporated into Hình Ảnh. Currently it is mac only (sorry, I'm a recovering mac fan and I haven't got round to rewriting this bit yet). The readme may still contain mention of Aperture (damn you Apple) although I have removed that dependancy from the code.

### Photos are stored as jpegs
This is temporary, just haven't got round to writing the code to check what kind of pics are actually there. For now they need to have filenames that end in .jpg (lower-case)

### Keywords are unique
Odd things will happen if you have 2 keywords in the keyword tree with the same name. At the moment there are no checks to stop this. If you are navigating through the keyword tree you see strange jumps to different parts of the tree then it's because you have duplicates. It's fairly easy to clean up with keyword merge though. Rename is untested in this situation, its behaviour with duplicte keywords should be considered undefined.

## The Name

Hình Ảnh means image in Vietnamese
 
## Development

Install the Node dependencies once, build the photo-api launcher, run the
tests, and build the development bundles:

        cd ~/Code/Clojure/hinh-anh
        npm install
        cd launcher && lein uberjar && cd ..
        lein test
        lein rebuild-dev
        ./node_modules/.bin/electron app/dev --no-sandbox

The launcher resolves `photo-api` from Clojars and writes
`launcher/target/uberjar/photo-api.jar`, which the app uses by default in
development.

`lein rebuild-dev` regenerates `app/dev/js/main.js`, `app/dev/js/front.js`,
and the ignored cljsbuild output directories. `externs/main.js` is checked-in
source. For interactive ClojureScript development, `lein run-figwheel` runs
Figwheel for `dev-front`.

To build and run the production bundles locally:

        lein rebuild
        ./node_modules/.bin/electron app/prod --no-sandbox

`lein rebuild` cleans and regenerates both development and production bundles.
To rebuild only the production bundles needed for packaging, use
`lein cljsbuild once prod-main prod-front`.

Launching the app normally uses your real live database at
`~/Pictures/photos.db` and the shared snapshot at
`~/Documents/org-mode/photos-latest.db`. To test without touching either:

    ANH_DATABASE_PATH=/tmp/photos-test.db \
    ANH_SNAPSHOT_PATH=/tmp/photos-test-snapshot.db \
    PHOTO_API_JAR=/home/iain/Code/Clojure/hinh-anh/launcher/target/uberjar/photo-api.jar \
    ./node_modules/.bin/electron app/prod --no-sandbox

## License

Copyright Iain Wood ©2018-2023  FIXME

Distributed under the Eclipse Public License either version 1.0 or (at
your option) any later version.

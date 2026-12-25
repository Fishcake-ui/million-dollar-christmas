```
Disclaimer: AI Was used in the making of this. Please No Hate. It Was used to make the .exe file, 4 songs and generation of the achievements. The Idea, Build and design were made by me. im not here to start an AI war 

MILLION DOLLAR CHRISTMAS  (source code, version 1.2.0, the AVEM edition)
========================================================================
Everything needed to change and rebuild the mod. Made by Fishcake #84134.
Special thanks: Alan Walker and all the Walkers.
In the game a drone is called an AVEM and the boss is called RX 8. The code and the file names keep
the words "drone" and "Krampus".

  src/main/java/fishcake/millionxmas/   the Java code. Each file starts with a note saying what it does,
                                        and its tunable numbers sit at the top under "NUMBERS YOU CAN TUNE".
      DroneItem.java, DroneGun.java     the AVEM in your hand: left click laser, charged shot, battery
      Drones.java                       the AVEM flying beside you (the wingman)
      BenchRecipes.java                 the seven AVEM recipes, written as little pictures
      WorkbenchBlock/Menu.java          Santa's Workbench and its growing grid
      Directions.java                   what Santa says after every AVEM, and /xmas next
      Krampus.java                      the boss (walker mech)
      Candy.java, Achievements.java     edible candy and the achievements handed out by code
      HubMusic.java                     the hub's songs: the opening theme first, then a shuffle
      HubBuilder.java                   builds the Snow Globe hub, giant leaf AVEM included
  src/main/resources/                   textures, models, names, recipes, loot tables, world generation, achievements.
  installer/main.go                     the one-click Windows installer (MillionDollarChristmas-Setup.exe), written in Go.
                                        To build it: zip the pack's "files" folder as installer/payload.zip, then in
                                        the installer folder run:  GOOS=windows GOARCH=amd64 go build -o MillionDollarChristmas-Setup.exe .
  tools/gen_textures.py                 draws every flat texture (pixel art written as letters). Run after changing art.
  tools/gen_data.py                     writes every data file (recipes, models, achievements, world generation).
                                        It needs the vanilla "data/minecraft" folder unpacked from the game jar:
                                        python3 tools/gen_data.py /path/to/data/minecraft
  tools/make_drone.py                   turns an AVEM mesh (.uemodel) into the blocky AVEM model and the hub statue plan.
  tools/drone_shape.json                the saved blocky AVEM, so gen_data.py works without the mesh.
  tools/make_boss.py                    turns a walker mesh (.obj) into the blocky boss model and paints it.
  tools/boss_shape.json                 the saved blocky boss, so gen_data.py works without the mesh.
  tools/uemodel.py, objmesh.py, meshview.py   small helpers used by the two tools above.
  tools/add_music.sh                    turns downloaded songs (mp3 or wav) into the game's .ogg files and puts them in the mod:
                                        bash tools/add_music.sh /folder/with/the/songs
  tools/render_test.py                  draws pictures from the self test's output files.
  LICENSE.txt                           the licence. The build copies it into the mod file as LICENSE_millionxmas.txt.
The original 3D mesh files are not included. To recolour an AVEM, change TIER_COLOURS in make_drone.py
and run gen_data.py. To recolour the boss, change COLOURS in make_boss.py and run gen_data.py.

BUILD
-----
Needs Java 25 and Gradle 9.9.4 (Fabric Loom 1.20.2 is downloaded by Gradle).
    gradle build
The mod file appears in build/libs/million-dollar-christmas-1.2.0.jar

SELF TEST
---------
    MILLIONXMAS_SELFTEST=1 MILLIONXMAS_EXIT=1 gradle runServer
(with run/eula.txt set to eula=true and level-type=millionxmas\:snow_globe in run/server.properties)
It prints 182 PASS or FAIL lines to the log.

Versions used: Minecraft 26.4.1, Fabric Loader 0.20.1, Fabric API 0.170.1+26.4.1.
```

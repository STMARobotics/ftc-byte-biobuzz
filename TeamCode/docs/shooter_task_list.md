# Turret Shooter Task List

This is the to-do list for building the turret shooter. It breaks the work into **tasks**, mostly one per class, so each one can be assigned to a person and checked off when it's done.

Each task says **what to read**, **what to do**, and **how to know it's done**. The details live in the other docs in this folder, and this list links straight to the right section.

| Doc | What it's for |
|---|---|
| [turret_shoot_command.md](turret_shoot_command.md) | The design: how everything fits together, plus a build guide for each class |
| [potential_issues.md](potential_issues.md) | Problems in the current code, and how to fix them |
| [limelight_setup.md](limelight_setup.md) | Setting up the Limelight camera itself |
| [tuning_guide.md](tuning_guide.md) | How to use the tuning OpModes, step by step |

---

## How to use this list

- **Find your tasks** in the summary below. Each task shows who it's assigned to.
- **Check things off as you finish them.** In GitHub, open this file, click the pencil (edit) icon, and change `- [ ]` to `- [x]`. Then commit the change.
- **Only check off a step once it's tested**, not just written.
- **One branch per task.** Name it after the task, like `t06-gate`. When the task is done, open a pull request and ask someone to look it over.
- **Stuck for more than 30 minutes? Ask.** That's normal, especially on Turret and ShootingCommandsFactory.
- **To reassign a task,** change the name next to it in the summary and in the task itself.

---

## Summary

| Task | What | Files | Needs first | Assigned to |
|---|---|---|---|---|
| T00 | Read the design and get set up | – | – | Mollie (@molliemur) |
| T01 | Fix the OpMode loops | `IvyManualOpMode`, `IvyAutoOpMode` | T00 | Mollie (@molliemur) |
| T02 | Constants | `Constants` | T00 | Mollie (@molliemur) |
| T03 | Class skeletons | new subsystem and command files | T02 | Mollie (@molliemur) |
| T04 | Servo tuning OpMode | `ServoTuningOpMode` | T02 | Mollie (@molliemur) |
| T05 | Limelight camera setup | (camera and web interface) | tag IDs from the game manual | Mollie (@molliemur) |
| T06 | Gate | `Gate` | T03, T04 | Mollie (@molliemur) |
| T07 | Hood | `Hood` | T03, T04 | Mollie (@molliemur) |
| T08 | Limelight class | `Limelight` | T03, T05 | Mollie (@molliemur) |
| T09 | Shooter (flywheel) | `Shooter` | T03 | Mollie (@molliemur) |
| T10 | Turret | `Turret` | T03, T08 | Mollie (@molliemur) |
| T11 | Turret calibration OpMode | `TurretCalibrationOpMode` | T10 | Mollie (@molliemur) |
| T12 | Shot table (code and JSON file) | `ShotTable`, `shot_table.json` | T03 | Mollie (@molliemur) |
| T13 | Bindings | `Bindings` | T00 | Mollie (@molliemur) |
| T14 | ShootingCommandsFactory | `ShootingCommandsFactory` | T03 (testing needs T06–T10, T12) | Mollie (@molliemur) |
| T15 | Wiring it together, and red/blue OpModes | `Robot`, OpModes | T01, T13, T14 | Mollie (@molliemur) |
| T16 | Shot tuner (generated with AI) | `ShotTableTuner` | T06–T12 | Mollie (@molliemur) |
| T17 | Tuning and filling the shot table | `Constants`, `shot_table.json` | T15, T16 | Mollie (@molliemur) |
| T18 | Full robot test | – | T17 | Mollie (@molliemur) |
| T19 | Clean-up | legacy files | T18 | Mollie (@molliemur) |

**Progress:**

- [ ] T00 Read the design and get set up
- [X] T01 Fix the OpMode loops
- [X] T02 Constants
- [X] T03 Class skeletons
- [ ] T04 Servo tuning OpMode
- [ ] T05 Limelight camera setup
- [ ] T06 Gate
- [ ] T07 Hood
- [ ] T08 Limelight class
- [ ] T09 Shooter (flywheel)
- [ ] T10 Turret
- [ ] T11 Turret calibration OpMode
- [X] T12 Shot table (code and JSON file)
- [ ] T13 Bindings
- [ ] T14 ShootingCommandsFactory
- [ ] T15 Wiring it together, and red/blue OpModes
- [ ] T16 Shot tuner (generated with AI)
- [ ] T17 Tuning and filling the shot table
- [ ] T18 Full robot test
- [ ] T19 Clean-up

### What can happen at the same time

An arrow means "must be done before". Tasks on the same level with no arrow between them can be worked on **at the same time** by different people.

```mermaid
flowchart LR
    T00[T00 Read + setup] --> T01[T01 OpMode loops]
    T00 --> T02[T02 Constants]
    T00 --> T13[T13 Bindings]
    T02 --> T03[T03 Skeletons]
    T02 --> T04[T04 Servo tuning OpMode]
    T05[T05 Limelight camera setup]
    T03 --> T06[T06 Gate]
    T04 --> T06
    T03 --> T07[T07 Hood]
    T04 --> T07
    T03 --> T08[T08 Limelight class]
    T05 --> T08
    T03 --> T09[T09 Shooter]
    T03 --> T12[T12 Shot table code]
    T08 --> T10[T10 Turret]
    T10 --> T11[T11 Calibration OpMode]
    T03 --> T14[T14 ShootingCommandsFactory]
    T01 --> T15[T15 Wiring]
    T13 --> T15
    T14 --> T15
    T06 --> T15
    T07 --> T15
    T09 --> T15
    T11 --> T15
    T12 --> T15
    T06 --> T16[T16 Shot tuner]
    T07 --> T16
    T09 --> T16
    T11 --> T16
    T12 --> T16
    T15 --> T17[T17 Tuning + shot table]
    T16 --> T17
    T17 --> T18[T18 Full test]
    T18 --> T19[T19 Clean-up]
```

**Why T03 matters:** once the skeletons exist, every class has its methods (even if they're empty), so the code **compiles**. People can then write Gate, Hood, Shooter, ShotTable and ShootingCommandsFactory at the same time without waiting for each other.

---

## Open decisions

These need an answer from the team. Some tasks can't finish until they're decided.

- [ ] **What are the goal AprilTag IDs and the tag size?** From the game manual. Blocks T05.
- [ ] **Which hood servo are we using?** Until then, `Hood.isAtTarget()` stays a stub. See [Task 3](turret_shoot_command.md#task-3).

**Already decided:**
- [x] **Choosing the alliance:** by OpMode. There's a red and a blue version of each TeleOp and auto. See [Task 10](turret_shoot_command.md#task-10).
- [x] **No manual turret re-zero button.** If the turret's zero is wrong: stop, turn the turret to home by hand, **restart the robot app**, and start again. See [Getting from auto to TeleOp](turret_shoot_command.md#auto-to-teleop).

---

## T00 – Read the design and get set up

**Assigned to:** Mollie (@molliemur)

Everyone working on the shooter should do this first.

**Read:**
- [ ] [What it does](turret_shoot_command.md#what-it-does) and [How this fits the existing code](turret_shoot_command.md#fits)
- [ ] [Key ideas 2.1–2.4](turret_shoot_command.md#key-ideas): subsystems with state, the three kinds of commands, how commands end, how the trigger works
- [ ] [Ivy in one minute](turret_shoot_command.md#ivy)
- [ ] [The shoot tree](turret_shoot_command.md#shoot-tree) and [the home tree](turret_shoot_command.md#home-tree)
- [ ] Look over the [class diagrams](turret_shoot_command.md#class-diagram). They show every class and method you'll build.
- [ ] Skim [Appendix A](turret_shoot_command.md#appendix-a) (example code) and [Appendix B](turret_shoot_command.md#appendix-b) (loop by loop)

**Set up:**
- [ ] Pull the latest code and make sure it builds in Android Studio
- [ ] Deploy it to the robot once, and run `Blue TeleOp` (it was `IvyManualOpMode`) to make sure driving works

**Done when:** you can explain to someone else what `periodic()` does and why `trackCommand` needs an `end` step.

---

## T01 – Fix the OpMode loops

**Assigned to:** Mollie (@molliemur)
**Files:** `Opmode/IvyManualOpMode.java`, `Opmode/IvyAutoOpMode.java`
**Read:** [Issue 1](potential_issues.md#issue-1), [Issue 1b](potential_issues.md#issue-1b)

This is a small task, but everything else needs it. Without it, no button works and no telemetry shows.

- [X] In TeleOp, call `Bindings.update()` every loop, before `Scheduler.execute()`
- [X] In both OpModes, call `telemetry.update()` every loop, after `Scheduler.execute()`

**Done when:**
- [X] Telemetry from `drive.periodic()` (heading, motor powers) shows on the Driver Hub while driving

---

## T02 – Constants

**Assigned to:** Mollie (@molliemur)
**Files:** `globals/Constants.java`
**Read:** [Task 1](turret_shoot_command.md#task-1), [Issue 3](potential_issues.md#issue-3), [Issue 7](potential_issues.md#issue-7), [Issue 8](potential_issues.md#issue-8)

- [X] Add every constant in the Task 1 tables, using the starting values, each with a `// TUNE` comment
- [X] Change the servo positions (`HOOD_HOME`, `GATE_OPEN`, `GATE_CLOSED`, and the kicker ones) from `int` to `double`
- [X] Rename `linearDistance` and `time` to clear names (issue 3)
- [X] Set the dpad presets to 0, 180, 90 and -90 for now. T11 checks the left/right sign. *(Changed 2026-12-06: 0° is now the back, so back = 0 and there's no front preset.)*

**Done when:**
- [X] The code builds
- [X] Every constant still needing a real value has a `// TUNE` comment

---

## T03 – Class skeletons

**Assigned to:** Mollie (@molliemur)
**Files:** `subsystems/Hood.java`, `shooting/ShotTable.java`, `commands/ShootingCommandsFactory.java` (new), plus `Gate`, `Shooter`, `Turret`, `Limelight` (existing)
**Read:** [Class diagram 4.1, Robot code](turret_shoot_command.md#class-diagram-robot)

Make every class and method from class diagram 4.1 exist, **with empty bodies**, so the code compiles and others can work at the same time.

- [X] Create the new classes: `Hood`, `ShotTable` (with its `ShotParams` helper) and `ShootingCommandsFactory`
- [X] Add the `TurretMode` enum to `Turret`
- [X] Add every constructor and method from diagram 4.1 to every class, with the right name, parameters and return type
- [X] Fill each method body with the simplest thing that compiles: return `false`, `0`, or `Command.build()`, and add a `// TODO T##` comment naming the task that will fill it in
- [X] Don't change any working behavior yet

**Done when:**
- [X] The code builds
- [X] Every constructor and method in diagram 4.1 exists

---

## T04 – Servo tuning OpMode

**Assigned to:** Mollie (@molliemur)
**Files:** `opmodes/ServoTuningOpMode.java`
**Read:** [Tuning guide, step 1](tuning_guide.md#1-servo-positions-servo-tuning)

A small TeleOp for finding servo positions safely. The OpMode itself has already been written (generated with AI); what's left is checking it and using it to find the numbers.

- [X] Write the OpMode: dpad left/right chooses the gate, hood or kicker; A enables the chosen servo (nothing is sent to it until then); dpad up/down nudges by 0.01 and the bumpers by 0.05; telemetry shows the chosen servo and its position
- [ ] Read through the code and make sure you understand it
- [ ] Build, deploy, and check it appears as "Servo Tuning" in the TeleOp list
- [ ] Find and write down: `GATE_OPEN`, `GATE_CLOSED`, `HOOD_HOME`, `HOOD_MIN`, `HOOD_MAX`
- [ ] Put those numbers into `Constants.java`

**Done when:**
- [ ] All five numbers are in `Constants.java`, and none of them makes a servo press against anything

---

## T05 – Limelight camera setup

**Assigned to:** Mollie (@molliemur)
**Read:** all of [limelight_setup.md](limelight_setup.md)

This is mostly hardware and the Limelight web interface, not code. Follow the setup doc's [checklist](limelight_setup.md#checklist):

- [ ] [Mount](limelight_setup.md#mounting) and [wire](limelight_setup.md#wiring) the camera, with cable slack for the full turret range
- [ ] [Update the firmware](limelight_setup.md#firmware)
- [ ] [Add it to the robot configuration](limelight_setup.md#robot-config) with the name `Limelight`
- [ ] [Set up pipeline 0 (blue) and pipeline 1 (red)](limelight_setup.md#pipelines) with the goal tag ID filters
- [ ] [Back up the pipeline files](limelight_setup.md#backup) to GitHub
- [ ] [Test with the SDK sample](limelight_setup.md#testing)

The crosshair step needs the turret working, so it's done in T11.

**Done when:**
- [ ] The SDK sample shows only blue's tags on pipeline 0, and only red's on pipeline 1

---

## T06 – Gate

**Assigned to:** Mollie (@molliemur)
**Files:** `subsystems/Gate.java`
**Read:** [Task 2](turret_shoot_command.md#task-2), [Appendix A.2](turret_shoot_command.md#a2)

- [X] Constructor sends `GATE_CLOSED` straight to the servo
- [X] `open` field and `isOpen()`
- [X] `open()` and `close()` send the servo position and update `open`
- [X] `openCommand()` and `closeCommand()`

**Done when:**
- [ ] The Task 2 check passes (test buttons open and close the gate)

---

## T07 – Hood

**Assigned to:** Mollie (@molliemur)
**Files:** `subsystems/Hood.java`, `subsystems/Turret.java` (remove the hood from it)
**Read:** [Task 3](turret_shoot_command.md#task-3), [Issue 20](potential_issues.md#issue-20)

- [X] Move the hood servo out of `Turret` into `Hood`
- [X] Constructor sends `HOOD_HOME` straight to the servo
- [X] `setPosition`, keeping the position between `HOOD_MIN` and `HOOD_MAX`
- [X] `hoodToHome()` and `homeCommand()`
- [X] `isAtTarget()` as a stub that returns true, with a `// TODO` comment

**Done when:**
- [ ] The Task 3 check passes (the hood moves to min, max and home)

---

## T08 – Limelight class

**Assigned to:** Mollie (@molliemur)
**Files:** `subsystems/Limelight.java`
**Read:** [Task 4](turret_shoot_command.md#task-4), [Key idea 2.5](turret_shoot_command.md#key-ideas-aiming), [Appendix A.8](turret_shoot_command.md#a8), [Issue 4](potential_issues.md#issue-4)

- [X] Fields for the chosen tag (`hasTarget`, `tagId`, `tx`, `ty`, `area`, `frameTime`) and the smoothing
- [X] Constructor switches to our alliance's pipeline
- [X] `pipelineSwitcher` saves `expectedPipeline` and clears the target
- [X] `periodic()`:
  - [X] ignores bad results and results from the old pipeline
  - [X] skips repeated frames
  - [X] picks the closest tag, and sticks with it
  - [X] smooths `ty`
  - [X] adds telemetry
- [X] Simple getters

**Done when:**
- [ ] The Task 4 checks pass
- [ ] You've written down whether `tx` is positive when the target is to the right (T10 needs this)

---

## T09 – Shooter (flywheel)

**Assigned to:** Mollie (@molliemur)
**Files:** `subsystems/Shooter.java`
**Read:** [Task 5](turret_shoot_command.md#task-5), [Appendix A.4](turret_shoot_command.md#a4), [Issue 2](potential_issues.md#issue-2), [Issue 3](potential_issues.md#issue-3), [Issue 3b](potential_issues.md#issue-3b), [Issue 19](potential_issues.md#issue-19)

- [X] Remove `extends SubsystemBase` and all SolversLib imports. Use `DcMotorEx` instead of `MotorEx` (see [Hardware classes](turret_shoot_command.md#hardware-classes))
- [X] Constructor: plain power mode, **float** at zero power, battery voltage sensor
- [X] `setRPM` (field on the left of the `=`), `idle()`, `stop()`, `getCurrentRPMs()`, `isFlywheelReady()`. `setRPM` and `stop` only set `targetRPM`; `periodic()` does the motor control (no `setVelocity`)
- [X] `spinUpCommand()` and `idleCommand()`
- [X] `periodic()` with feedforward plus correction, battery adjustment, and power that's never negative
- [X] Fixed 2026-12-06: the motor is now reversed in the constructor, and `periodic()` sends positive power. Before this, the RPM read negative, so the shooter was never "ready". Check on the robot that the wheel spins the right way and the RPM is positive.

**Done when:**
- [ ] The Task 5 check passes: it holds about 3000 RPM, and coasts down on idle

---

## T10 – Turret

**Assigned to:** Mollie (@molliemur)
**Files:** `subsystems/Turret.java`
**Read:** [Task 6](turret_shoot_command.md#task-6), [Key idea 2.5](turret_shoot_command.md#key-ideas-aiming), [Getting from auto to TeleOp](turret_shoot_command.md#auto-to-teleop), [Appendix A.1](turret_shoot_command.md#a1), [A.3](turret_shoot_command.md#a3), [A.5](turret_shoot_command.md#a5), [A.6](turret_shoot_command.md#a6), [Appendix B.1](turret_shoot_command.md#b1-turret-trigger-pressed-with-the-target-in-view), [Issues 5](potential_issues.md#issue-5), [6](potential_issues.md#issue-6), [11](potential_issues.md#issue-11), [21](potential_issues.md#issue-21)

This is the biggest task. Take it one step at a time.

- [X] Remove the hood and the Limelight creation from `Turret`, and all SolversLib imports. Use `DcMotorEx` and Pedro's `PIDController` instead (see [Hardware classes](turret_shoot_command.md#hardware-classes)). Pedro's `calculate` takes the **error**, not the current position.
- [X] Constructor takes the `Limelight`, and uses the static `encoderZeroed` rule
- [X] `getAngleDeg()` and `wrap()`
- [X] `setTargetAngle`, `hold`, `startTracking`, `usePreset`
- [X] `atTarget`, `isLocked`, `isAimed`, `getMode`, `getTargetDeg`
- [X] `periodic()`: tracking with each frame used once, then the PID with the **angle limits**
- [X] `trackCommand()` with its **required** `end` step, `turnToCommand()`, `homeCommand()`, `presetCommand()`
- [X] Set a starting `TURRET_KP` (0.01)
- [X] Make `TURRET_TICKS_PER_DEG` a `double`, and rename `TURRET_KL` to `TURRET_KI` (it's the integral gain)

**Safety:** keep `TURRET_MAX_POWER` low (about 0.3) until the limits have been tested in T11.

**Done when:**
- [ ] The Task 6 checks pass (after T11 has checked the limits)

---

## T11 – Turret calibration OpMode

**Assigned to:** Mollie (@molliemur)
**Files:** new `Opmode/TurretCalibrationOpMode.java`
**Read:** [Task 7](turret_shoot_command.md#task-7), [limelight_setup.md → Crosshair](limelight_setup.md#crosshair), [Tuning guide, steps 3–5](tuning_guide.md#3-turret-calibration-turret-calibration)

- [X] Write the OpMode as described in Task 7 (generated with AI). Raw encoder ticks work now; angles, button moves and `tx` need T08 and T10 first.
- [ ] Read through the code and make sure you understand it
- [ ] Check `TURRET_TICKS_PER_DEG` with the 90° button, and fix it if needed
- [ ] Check that the turret stops at -150° and 150°, before the hard stops
- [ ] Set the left/right preset signs
- [ ] Set the Limelight crosshair left/right, so `tx` is 0 when the shooter is lined up (both pipelines)

**Done when:**
- [ ] 90° really is 90°, the limits hold, and the presets point the right way

---

## T12 – Shot table (code and JSON file)

**Assigned to:** Mollie (@molliemur)
**Files:** `shooting/ShotTable.java` (new folder), `TeamCode/src/main/assets/shot_table.json` (new)
**Read:** [Task 8](turret_shoot_command.md#task-8)

The code and a starting file with no rows (single shot). Filling in the real numbers is T17.

- [X] Create `shot_table.json` in `TeamCode/src/main/assets`, with `"rows": []` (single shot until the table is tuned)
- [X] `SINGLE_SHOT_RPM` and `SINGLE_SHOT_HOOD` in `Constants.java`
- [X] `ShotParams` helper class, made `public static` so other classes can read `rpm` and `hood`
- [X] Constructor that reads the JSON text into the `TreeMap`, and uses the single shot if it's empty or broken
- [X] `fromAsset()`, `isSingleShot()`, `size()` and `getMinRpms()`
- [X] `fetchShotParams()` with clamping and blending (not just `table.get`, which only finds exact rows)

**Done when:**
- [X] The Task 8 checks pass: an exact row, a halfway value and both ends give the right answers, and an empty, missing or broken file gives the single shot without crashing (checked on a computer; check `fromAsset` on the robot in T15)

---

## T13 – Bindings

**Assigned to:** Mollie (@molliemur)
**Files:** `controls/Bindings.java`
**Read:** [Task 10 → Bindings](turret_shoot_command.md#task-10), [Issue 12](potential_issues.md#issue-12)

- [X] `getDriverLeftTriggerButton()` (pressed when the trigger is past 0.5). Shooting moved to the driver's gamepad (one controller for now).
- [X] Driver dpad down, left and right buttons (no dpad up: there's no front preset)

**Done when:**
- [ ] A test binding on each new button shows a telemetry message when pressed

---

## T14 – ShootingCommandsFactory

**Assigned to:** Mollie (@molliemur)
**Files:** `commands/ShootingCommandsFactory.java`
**Read:** [Task 9](turret_shoot_command.md#task-9), [Command trees](turret_shoot_command.md#command-trees), [Appendix A.7](turret_shoot_command.md#a7)

This can be **written** as soon as T03 is done, because the skeletons compile. It can only be **tested** once the subsystems work.

- [X] Make `Robot`'s parts reachable from the factory (public fields or getters)
- [X] `readyToFire()`
- [X] `aimShotCommand()`
- [X] `createFeedBallsCommand()`
- [X] `shootCommand()`
- [X] `homeCommand()`
- [X] `autoShootCommand(double seconds)`

**Done when:**
- [ ] The Task 9 checks pass

---

## T15 – Wiring it together, and red/blue OpModes

**Assigned to:** Mollie (@molliemur)
**Files:** `globals/Robot.java`, OpModes (shared TeleOp and auto, plus red and blue versions of each)
**Read:** [Task 10](turret_shoot_command.md#task-10), [Class diagram 4.2, OpModes](turret_shoot_command.md#class-diagram-opmodes), [Issue 9](potential_issues.md#issue-9), [Issue 9b](potential_issues.md#issue-9b)

- [X] `Robot` creates the Limelight once, then the turret (given the Limelight), shooter, hood, gate and shot table, and logs the alliance, pipeline and shot table mode
- [X] `Robot.init` switches the Limelight pipeline from `ALLIANCE_COLOR` (done in the `Limelight` constructor)
- [X] Make Red TeleOp, Blue TeleOp, Red Auto and Blue Auto. Each one only sets `ALLIANCE_COLOR`; the shared classes hold all the logic and set it **before** `Robot.init`
- [X] Red Auto preselects Red TeleOp, and Blue Auto preselects Blue TeleOp
- [X] Schedule the shooter, turret and Limelight `periodic()` commands, for TeleOp **and** auto
- [X] Bind the trigger: press cancels `home` then schedules `shoot`; release cancels `shoot` then schedules `home`
- [X] Bind the dpad to the turret presets

**Done when:**
- [ ] The robot starts without errors in all four OpModes
- [ ] Telemetry shows the right pipeline for each color
- [ ] The trigger and dpad do something

---

## T16 – Shot tuner (generated with AI)

**Assigned to:** Mollie (@molliemur)
**Files:** `pedroPathing/Procedures/ShotTableTuner.java`, `pedroPathing/Tuning.java`, `GATE_SINGLE_SHOT_MS` in `Constants.java`
**Read:** [Tuning guide, step 7](tuning_guide.md#7-the-shot-table-shot-table-tuner), [The shot tuner](turret_shoot_command.md#shot-tuner), [Appendix C](turret_shoot_command.md#appendix-c)
**Needs first:** Gate, Hood, Shooter, Turret tracking and ShotTable all working on the robot (T06–T12)

The shot tuner runs in Pedro's AutoTune web page. It has already been generated with AI from the prompt in Appendix C. What's left is checking it and trying it on the robot.

- [X] Generate the tuner from the Appendix C prompt (`ShotTableTuner.java`, registered in `Tuning.java`)
- [ ] Read everything it wrote, and make sure you understand what each part does. Ask about anything that's unclear.
- [ ] Check its changes to existing files. It only added the `@Tuner` method in `Tuning.java` and `GATE_SINGLE_SHOT_MS` in `Constants.java`.
- [ ] Build and deploy
- [ ] Open the AutoTune page (`http://192.168.43.1:10158` while connected to the robot's Wi-Fi), and check "Shot Table Tuner" is listed
- [ ] Try it at **one** spot: the turret locks on, firing sends one ball, and the page records the row
- [ ] Tune `GATE_SINGLE_SHOT_MS` so exactly one ball goes through
- [ ] Check the JSON it shows matches the `shot_table.json` format
- [ ] Open a pull request

**Done when:**
- [ ] One full round at one spot works, and its JSON loads correctly when pasted into `shot_table.json`

---

## T17 – Tuning and filling the shot table

**Assigned to:** Mollie (@molliemur)
**Read:** [Tuning guide](tuning_guide.md) (all steps), [Tuning order](turret_shoot_command.md#tuning), [Task 1](turret_shoot_command.md#task-1) (how to find each number), [The shot tuner](turret_shoot_command.md#shot-tuner)

Follow the tuning order:

- [ ] Flywheel `KS` and `KV` with the **Flywheel Tuning** OpMode (`FlywheelTuningOpMode`, already written), then `KP` once the Shooter works
- [ ] Turret `KP` and `KD`
- [ ] Shot table: use the shot tuner (T16) at 5–7 spots on the field, from closest to farthest
- [ ] Paste the tuner's JSON into `shot_table.json`, commit and deploy (or, for one shooting spot, leave `rows` empty and set `SINGLE_SHOT_RPM` and `SINGLE_SHOT_HOOD`)
- [ ] Set `MIN_LAUNCH_RPM` to the lowest RPM in the table (`getMinRpms()`)
- [ ] `FLYWHEEL_RPM_TOLERANCE` and `TURRET_AIM_TOLERANCE_DEG`
- [ ] Try `FLYWHEEL_IDLE_RPM` at 0, and only raise it if spin-up is too slow

**Done when:**
- [ ] Shots score reliably from every spot in the table
- [ ] Every `// TUNE` constant has a tested value

---

## T18 – Full robot test

**Assigned to:** Mollie (@molliemur)
**Read:** the checks at the end of [Task 10](turret_shoot_command.md#task-10), and [Task 9](turret_shoot_command.md#task-9) for auto

- [ ] Hold the trigger: lock on, spin up, hood moves, gate opens and stays open
- [ ] Release: gate closes, flywheel coasts, turret and hood go home, turret mode shows `HOLD`
- [ ] Press again while homing: it goes straight back to shooting
- [ ] Press and release several times: it behaves the same every time
- [ ] Dpad presets turn the turret, and work while shooting when not locked
- [ ] Target out of view: the turret stays still until the dpad points it at the target
- [ ] Test auto: `turnToCommand` then `autoShoot` shoots and puts everything home
- [ ] Run auto, then TeleOp **without** turning the robot off: the turret angle is still right
- [ ] Practice the zero recovery: turn the turret by hand, stop, put it at home, **Restart Robot**, start TeleOp. The angle should read 0 at home
- [ ] Test on **both** alliances

**Done when:**
- [ ] Every check above passes

---

## T19 – Clean-up

**Assigned to:** Mollie (@molliemur)
**Read:** [Issue 10](potential_issues.md#issue-10), [Issue 19](potential_issues.md#issue-19), [Issue 22](potential_issues.md#issue-22)

- [X] Delete the legacy command classes (`AutoShootCommand`, `ManualShoot`, `VomitCommand`, `IntakeCommand`, `DriverControlCommand`, `DriveForwardCommand`) and the legacy SolversLib OpModes (`DriverControlledOpMode`, `SimpleAutoOpMode`)
- [X] Convert `Intake`, `Kicker` and `Otos` off SolversLib ([Issue 19](potential_issues.md#issue-19)). `Otos` was an empty class, so it was deleted.
- [X] Once nothing imports SolversLib, remove the two `org.solverslib` lines from `build.dependencies.gradle`, and check it still builds
- [ ] Fix the `driveForward` timer (issue 10)
- [ ] Replace "I don't know what this does" and "made up" comments with real explanations
- [ ] Update the design docs if anything was built differently from how they describe it

**Done when:**
- [ ] The code builds with no unused legacy files, and the docs match the code

---

## Not part of this list

These are in the docs but outside the shooter work for now:
- The `Button` toggle problems ([Part 3 of the issues doc](potential_issues.md#part-3)), which matter for the intake.
- The kicker.
- [Later improvements](turret_shoot_command.md#later) to the shooter, like automatic search and closing the gate between shots.

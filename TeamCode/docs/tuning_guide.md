# Shooter Tuning Guide

This guide walks through **tuning the shooter** with the tuning OpModes: what each one finds, when you can use it, how to drive it, and what to do with the numbers.

It goes with the other docs in this folder:
- [turret_shoot_command.md](turret_shoot_command.md): the design, including what each constant means ([Task 1](turret_shoot_command.md#task-1))
- [shooter_task_list.md](shooter_task_list.md): who's doing what, and what's done
- [limelight_setup.md](limelight_setup.md): setting up the camera itself

---

## The tools

| Tool | Where you run it | What it finds | Can be used |
|---|---|---|---|
| **Servo Tuning** | Driver Station → TeleOp list → "Servo Tuning" | `GATE_OPEN`, `GATE_CLOSED`, `HOOD_HOME`, `HOOD_MIN`, `HOOD_MAX`, kicker positions | **Now** |
| **Flywheel Tuning** | Driver Station → TeleOp list → "Flywheel Tuning" | `FLYWHEEL_KS`, `FLYWHEEL_KV` | **Now** |
| **Turret Calibration** | Driver Station → TeleOp list → "Turret Calibration" | `TURRET_TICKS_PER_DEG`, the left/right preset signs, turret PID, the Limelight crosshair | Raw encoder ticks **now**. Everything else once the Turret (T10) and Limelight (T08) classes are done. |
| **Shot Table Tuner** | Laptop browser → Pedro's AutoTune page | The rows of `shot_table.json` | Once Gate, Hood, Shooter, Limelight and Turret tracking work (T06–T12) |

The three TeleOp tools are in the **"Tuning"** group on the Driver Station. The code is in `opmodes/` (the TeleOps) and `pedroPathing/Procedures/ShotTableTuner.java` (the shot tuner).

---

## Do them in this order

Each step uses numbers from the one before it.

1. [Servo positions](#1-servo-positions-servo-tuning): gate, hood, kicker
2. [Flywheel feedforward](#2-flywheel-feedforward-flywheel-tuning): `KS` and `KV`
3. [Turret calibration](#3-turret-calibration-turret-calibration): ticks per degree, limits, which way is positive
4. [Turret PID](#4-turret-pid-turret-calibration): `KP` and `KD`
5. [Limelight crosshair](#5-limelight-crosshair-turret-calibration): so `tx` = 0 means "lined up"
6. [Flywheel correction](#6-flywheel-correction-kp): `KP`
7. [The shot table](#7-the-shot-table-shot-table-tuner)
8. [Final adjustments](#8-final-adjustments): tolerances and minimum speeds

---

## Before every tuning session

**Safety:**
- [ ] Keep hands, sleeves and hair away from the **flywheel**. It keeps spinning for a while after power is cut.
- [ ] Keep hands clear of the **turret**. It can turn suddenly.
- [ ] Have someone ready on the Driver Station's **Stop** button.
- [ ] For turret work, check the Limelight cable has slack through the full turret range.

**Setup:**
- [ ] **Charge the battery.** Flywheel numbers depend on battery voltage. Start each session with a fresh battery (above 13 V).
- [ ] **Put the turret at home** (facing forward, 0°) before starting any OpMode that uses the turret. This matters most right after deploying new code: see [Getting from auto to TeleOp](turret_shoot_command.md#auto-to-teleop).
- [ ] Connect **gamepad 1** on the Driver Station (press Start + A on it).
- [ ] Have a notebook, or this doc's [record sheet](#record-sheet), ready to write numbers down.

**How changing a constant works:** the constants in `Constants.java` are `final`, so the robot only sees a new value after you **edit it, rebuild and deploy**. During a session, write the numbers down, then change `Constants.java` once at the end, rather than redeploying after every small change.

---

## 1. Servo positions (Servo Tuning)

**Finds:** `GATE_OPEN`, `GATE_CLOSED`, `HOOD_HOME`, `HOOD_MIN`, `HOOD_MAX`, and the kicker positions.
**Task:** [T04](shooter_task_list.md#t04--servo-tuning-opmode)

### Controls (gamepad 1)

| Button | Does |
|---|---|
| Dpad left / right | Choose the servo: Gate, Hood or Kicker |
| A | **Enable** the chosen servo. Nothing is sent to it until you do. |
| B | Disable the chosen servo. It stops being sent positions, and holds where it is. |
| Dpad up / down | Nudge by 0.01 |
| Right / left bumper | Nudge by 0.05 |

**Why "enable"?** A servo doesn't move until it's sent a position, and a wrong first position could slam it into the robot. Each servo starts at the value already in `Constants.java`, and only moves once you press A.

If a servo shows "not configured", its name in the robot configuration doesn't match `Constants.java` (`Gate`, `Hood`, `Kicker`).

### Steps

1. Start **Servo Tuning** and press Play.
2. **Gate:**
   1. Choose "Gate" and press A.
   2. Nudge it until the gate fully **blocks** the balls. Write down the position: that's `GATE_CLOSED`.
   3. Nudge it until the gate is fully **open**, with balls passing freely. Write it down: that's `GATE_OPEN`.
3. **Hood:**
   1. Choose "Hood" and press A.
   2. Move it **slowly** toward one end until it's about to touch something, then back off by 0.02. Write it down.
   3. Do the same toward the other end.
   4. The **lower** number is `HOOD_MIN` and the **higher** is `HOOD_MAX`. If it moves the opposite way to what you expect, that's fine; just record which end is which.
   5. Choose where the hood should sit when stored. That's `HOOD_HOME`. It must be between `HOOD_MIN` and `HOOD_MAX`.
4. **Kicker** (only if you're working on it): find `KICKER_STORED` and `KICKER_ON_FLOOR` the same way.
5. Stop the OpMode, put the numbers in `Constants.java`, rebuild and deploy.
6. **Check:** run Servo Tuning again. Each servo should start at its new value when enabled, and none should press against anything.

**Note:** the servo positions in `Constants.java` must be `double`, not `int`. An `int` can only hold 0 or 1. They're all `double` now.

---

## 2. Flywheel feedforward (Flywheel Tuning)

**Finds:** `FLYWHEEL_KS` (power to overcome friction) and `FLYWHEEL_KV` (power per RPM).
**Task:** [T17](shooter_task_list.md#t17--tuning-and-filling-the-shot-table)

This runs the flywheel at a **fixed power** that you choose, and shows the speed it reaches. It talks to the motor directly, so it works before the Shooter class is finished.

**Check first:** `FLYWHEEL_TICKS_PER_REV` must be right, or every RPM shown is wrong. It's 28 for a bare goBILDA or REV motor at the motor shaft. If there's a gear or belt between the motor and the flywheel, multiply by how many times the motor turns for one flywheel turn.

### Controls (gamepad 1)

| Button | Does |
|---|---|
| A | Start / stop the wheel. Stop means power 0, and it coasts. |
| Dpad up / down | Power +/- 0.01 |
| Right / left bumper | Power +/- 0.05 |
| B | Set power back to 0 |

Telemetry shows the power, the RPM (smoothed and raw), the battery voltage, and a **KV estimate** once the wheel is spinning.

### Steps

**KS (do this first):**
1. Start **Flywheel Tuning**, press Play, then press A to start the wheel (the power is 0).
2. Press **dpad up** once at a time, waiting a second between presses.
3. The power where the wheel **just starts turning** is `KS`. Typically it's somewhere around 0.02 to 0.1.
4. Press B to set the power back to 0. Repeat once more to check you get about the same number.
5. Put `KS` into `Constants.java`. The KV estimate uses it, so **rebuild and deploy before doing KV**.

**KV:**
1. Start Flywheel Tuning again and press A.
2. Use the bumpers to go to about **0.8** power.
3. Wait **several seconds** for the smoothed RPM to stop changing. Write down the **KV estimate**.
4. Go to about **0.5** power, wait, and write down the KV estimate again.
5. The two should be close. Use their **average** as `KV`.
6. Press A to stop, and let the wheel coast down before touching anything.

**What a sensible KV looks like:** `KV` is power **per RPM**, so it's a very small number. For example, if 0.8 power gives about 4000 RPM, `KV` is roughly 0.0002. If you see something like 0.8, the RPM reading or `FLYWHEEL_TICKS_PER_REV` is wrong. (The `0.8` currently in `Constants.java` is a placeholder.)

**Check:** with the new `KS` and `KV`, the Shooter's feedforward alone (Task 5, with `KP` at 0) should get within about 5% of a target RPM.

---

## 3. Turret calibration (Turret Calibration)

**Finds:** `TURRET_TICKS_PER_DEG`, whether the limits work, which way is positive, and the left/right preset signs.
**Task:** [T11](shooter_task_list.md#t11--turret-calibration-opmode)

**Ready when:** the Turret class (T10) is finished, and `TURRET_KP` is above 0 (see step 4). Before that, only the **raw encoder ticks** on telemetry are real.

**Before you start:**
- Put the turret at **home** (facing forward).
- Keep `TURRET_MAX_POWER` **low** (0.3 or less) until the limits are checked.
- Work out `TURRET_TICKS_PER_DEG` on paper first: (motor encoder ticks per rev × motor turns per turret turn) ÷ 360. Make it a `double`, not an `int`: with an `int`, dividing ticks by it drops the decimals and the angle reads in jumps.

### Controls (gamepad 1)

| Button | Does |
|---|---|
| Left stick X | Turn the turret slowly. It goes through the Turret class, so the limits still apply. |
| A | Go to 0° |
| B | Go to 90° |
| X | Go to -90° |
| Y | Go to 150° (the limit) |

Telemetry shows the turret angle, the target angle, the **raw encoder ticks**, the ticks-per-degree constant, the limits, and whether the Limelight sees the target (with `tx`).

### Steps

**Ticks per degree (can start before T10, using raw ticks):**
1. Start **Turret Calibration** with the turret at home. The raw ticks should read about 0.
2. Turn the turret **by hand** (or with the stick, once T10 works) exactly a quarter turn, using a protractor or a phone angle app.
3. Raw ticks ÷ 90 = `TURRET_TICKS_PER_DEG`. Compare it with your paper number. If they're far apart, recheck the gear ratio.

**Once T10 works:**
1. Press **B** (90°). Measure the real angle. If it isn't 90°, adjust `TURRET_TICKS_PER_DEG` and try again.
2. **Which way is positive?** At 0° the turret faces the **back** of the robot. When you pressed B, did the turret turn to point at the robot's **left** side or its **right** side? If **left**, `TURRET_PRESET_LEFT_DEG` = 90 and `TURRET_PRESET_RIGHT_DEG` = -90. If **right**, it's the other way round. (Right now the code has LEFT = -90 and RIGHT = 90, so check this.)
3. **Limits:** push the stick slowly toward -150° and then toward 150°. The turret **must stop** at each one, before it touches the hard stop. If it doesn't, press Stop at once and fix the limit code before going further.
4. Press A to go home (facing the back).

**For the drive team:** the turret can't face straight ahead of the robot. If the goal is in front, the turret waits at its limit, telemetry shows **OUT OF RANGE**, and it won't shoot. Turn the robot until OUT OF RANGE goes away.

---

## 4. Turret PID (Turret Calibration)

**Finds:** `TURRET_KP` and `TURRET_KD` (and `TURRET_KI`, the integral gain, which usually stays 0).
**Ready when:** T10 is done and the limits are checked (step 3).

1. Start with `TURRET_KP` small (try 0.01) and `TURRET_KD` at 0. Rebuild and deploy.
2. In Turret Calibration, press **A** (0°), then **B** (90°), then **A** again, watching each move.
3. Adjust `KP` (each change needs a rebuild and deploy):
   - **Too slow, or stops short of the target:** raise `KP` (try doubling it).
   - **Overshoots and swings back, or shakes:** lower `KP`, or add a little `KD` (start around a tenth of `KP`).
4. Aim for: gets to the target quickly, overshoots a little or not at all, and settles without shaking.
5. Test a big move too: **X** (-90°) to **Y** (150°).
6. If it always stops a degree or two short, a tiny `TURRET_KI` can close the gap. Usually it isn't needed.
7. Once it's good, raise `TURRET_MAX_POWER` a bit if you need faster turning, and check again.

---

## 5. Limelight crosshair (Turret Calibration)

**Finds:** the crosshair position in the Limelight's web interface, so `tx` = 0 means the shooter is lined up.
**Ready when:** T08 is done and the pipelines are set up ([limelight_setup.md](limelight_setup.md)).

1. Run Turret Calibration, and put the robot at a normal shooting distance.
2. Use the stick to turn the turret until a shot would go **straight at** the target.
3. Read `tx` on telemetry. If it isn't close to 0, move the crosshair **left or right** in the Limelight's web interface until it is. See [Crosshair](limelight_setup.md#crosshair).
4. Do this for **both** pipelines (red and blue).
5. Later, when shooting, if balls consistently go to one side, nudge the crosshair that way and test again.

**Only move the crosshair left and right.** Moving it up or down changes `ty`, which would make the shot table wrong.

---

## 6. Flywheel correction (KP)

**Finds:** `FLYWHEEL_KP`.
**Ready when:** the Shooter class (T09) holds a target RPM with its `periodic()`.

Flywheel Tuning only runs a fixed power, so it can't tune `KP`. Use the Task 5 check instead: in a test TeleOp, bind one button to `shooter.setRPM(3000)` and another to `shooter.idle()`, and show the RPM on telemetry.

1. Start with `FLYWHEEL_KP` at 0. The speed should settle near 3000 from feedforward alone.
2. Raise `KP` in small steps (try 0.0005 at a time).
3. Aim for: settles at the target quickly, and **recovers fast after a ball goes through**, without the speed wobbling up and down.
4. If the speed wobbles, `KP` is too high. Go back a step.

---

## 7. The shot table (Shot Table Tuner)

**Finds:** the rows of `shot_table.json`: for each shooting spot, the Limelight `ty`, the flywheel RPM, and the hood position.
**Task:** [T16](shooter_task_list.md#t16--shot-tuner-generated-with-ai) (try it out) and [T17](shooter_task_list.md#t17--tuning-and-filling-the-shot-table) (fill the table)
**Ready when:** Gate, Hood, Shooter, Limelight and Turret tracking all work, and steps 1–6 are done.

This tool runs in **Pedro's AutoTune** web page, on a laptop, while the robot runs a short test for each shot.

### Before you start

- **People:** one person on the **laptop**, one on the **Driver Station with gamepad 1**, and someone to **fetch balls** and watch where they land.
- **Robot:** turret at home, gamepad 1 connected, and a few balls loaded.
- **Spots:** pick 5 to 7 shooting spots, from the **closest** to the **farthest** you'll shoot from. Mark them on the field with tape.
- **Laptop:** connect it to the **robot's Wi-Fi**, then open **`http://192.168.43.1:10158`** in a browser. Choose **"Shot Table Tuner"**.

### How one round works

1. **Alliance.** The page asks which alliance's tags to look for. Pick the color of the goal you're shooting at.
2. **Settings.** The page asks for an **RPM** and a **hood position**.
   - The first time, it suggests `MIN_LAUNCH_RPM` and `HOOD_HOME`. After that, it starts from the last numbers you tried.
   - It won't accept an RPM above 6000, or a hood position outside `HOOD_MIN` to `HOOD_MAX`.
   - Press **Submit**.
3. **Test shot.** The page shows the test-shot instructions. Confirm, and the robot starts a short OpMode by itself. It shows on the Driver Station as **"Pedro Tuning"**.
   - The turret looks for the target and locks on. The flywheel and hood go to your settings.
   - **Watch the Driver Station.** It shows the smoothed `ty`, target and actual RPM, and whether the turret is locked and aimed, the flywheel ready, and the hood at its target.
   - When it says **"READY: press A to fire"**, press **A** on gamepad 1. The gate opens just long enough for **one** ball.
   - Then press **Stop on the web page** (not the Driver Station).
4. **Did it score?** The page asks. Answer honestly.
   - **Yes:** the row is saved (`ty`, RPM, hood).
   - **No:** it asks for new settings at the **same spot**. See "Adjusting a miss" below.
5. **Another spot?** Answer yes to move to the next spot, or no to finish.

### Adjusting a miss

Change **one thing at a time**, and only a little:

| The ball... | Try |
|---|---|
| Fell **short** | Raise the RPM by about 100 |
| Went **long** | Lower the RPM by about 100 |
| Hit the **front edge** of the goal | Raise the hood a little (about 0.02), or raise the RPM |
| Bounced **out** off the back | Lower the RPM, or try a steeper hood angle |
| Went **left or right** | That's aim, not the table. Fix the crosshair (step 5). |

**Get a good shot two or three times in a row** at a spot before answering "yes", so the row isn't a lucky shot. If you answer no, it just asks again at the same spot.

### When you finish

1. The page shows how many rows were recorded, and the **whole table as JSON**.
2. Copy the JSON into **`TeamCode/src/main/assets/shot_table.json`**, replacing what's there.
3. A backup copy is also saved on the robot as `/sdcard/FIRST/shot_table_tuned.json`, in case the page was closed by mistake.
4. Commit, rebuild and deploy.
5. Set `MIN_LAUNCH_RPM` to the **lowest RPM in the table** (`ShotTable.getMinRpms()`).

**Only one shooting spot?** Leave `"rows": []` empty and set `SINGLE_SHOT_RPM` and `SINGLE_SHOT_HOOD` in `Constants.java` instead. Every shot then uses those two numbers.

### Troubleshooting

| Problem | Check |
|---|---|
| The page won't load | Is the laptop on the robot's Wi-Fi? Is the robot powered on with the latest code deployed? |
| "Shot Table Tuner" isn't listed | Was the code with `ShotTableTuner` built and deployed? |
| Never says READY | Which part is "false" on the Driver Station? Turret not locked: is the target in view, on the right alliance? Flywheel not ready: is the RPM reachable? Hood not at target: see `isAtTarget()` in Task 3. |
| Pressing A does nothing | Is gamepad 1 connected (Start + A)? A only fires when READY, and only once per test. |
| Two balls go through | Lower `GATE_SINGLE_SHOT_MS` (starts at 300). |
| No ball goes through | Raise `GATE_SINGLE_SHOT_MS`. |
| "No shot recorded" | A wasn't pressed while READY. Try again at the same spot. |

### If the camera ever moves

The table is keyed on `ty`, so if the Limelight's **mount, tilt or crosshair height** changes, every row is wrong and the table must be tuned again.

---

## 8. Final adjustments

After the shot table is in, run the full shooter (hold the trigger) and fine-tune:

| Constant | What to look for |
|---|---|
| `FLYWHEEL_RPM_TOLERANCE` | Shots inconsistent? Make it smaller (try 30). The robot waits too long to fire? Make it bigger. |
| `TURRET_AIM_TOLERANCE_DEG` | Shots miss to the side? Make it smaller. The turret never says "aimed"? Make it bigger. |
| `MIN_LAUNCH_RPM` | Should equal the lowest RPM in the shot table. |
| `FLYWHEEL_IDLE_RPM` | Start at 0 (coast). Only raise it if the first shot takes too long to spin up, then check the battery after a full practice match. |
| `LOST_TIMEOUT_S` | The turret's lock flickers on and off? Raise it a little. |
| `TY_ALPHA` | The flywheel speed jitters while locked? Lower it (smoother but slower). |

---

## 9. Auto (Blue Auto / Red Auto)

The auto turns the turret to `AUTO_TURRET_START_DEG`, shoots for `AUTO_SHOOT_SECONDS`, then parks: left, forward, left. Every number below is in `Constants.java` and is made up until you test it.

1. **Start with timers** (`AUTO_USE_PEDRO = false`) if Pedro isn't trusted yet. Adjust `AUTO_LEFT_1_S`, `AUTO_FORWARD_S`, `AUTO_LEFT_2_S` and `AUTO_TIMED_POWER` until it parks where you want. Battery charge changes how far it goes, so test with a charged battery.
2. **Then try Pedro** (`AUTO_USE_PEDRO = true`). Measure the moves in inches and set `AUTO_LEFT_1_IN`, `AUTO_FORWARD_IN` and `AUTO_LEFT_2_IN`. Pedro uses the OTOS to drive exact distances, so it should be the same every time.
3. **Shooting:** set `AUTO_TURRET_START_DEG` so the goal is in the camera's view from the starting spot, and `AUTO_SHOOT_SECONDS` long enough to empty the robot.
4. Check **both** Blue Auto and Red Auto. If red's side is a mirror image, it may need to move right instead of left.

---

## Record sheet

Fill this in as you go, then copy the values into `Constants.java`. Keep it in the doc as a record, so you can see when each value last changed.

| Constant | Value | Date | Tuned by | Notes |
|---|---|---|---|---|
| `GATE_CLOSED` | | | | |
| `GATE_OPEN` | | | | |
| `HOOD_MIN` | | | | |
| `HOOD_MAX` | | | | |
| `HOOD_HOME` | | | | |
| `KICKER_STORED` | | | | |
| `KICKER_ON_FLOOR` | | | | |
| `FLYWHEEL_TICKS_PER_REV` | | | | |
| `FLYWHEEL_KS` | | | | |
| `FLYWHEEL_KV` | | | | at 0.8 power: ____ at 0.5 power: ____ |
| `FLYWHEEL_KP` | | | | |
| `TURRET_TICKS_PER_DEG` | | | | |
| `TURRET_PRESET_LEFT_DEG` / `RIGHT_DEG` | | | | 90° turned the turret to the robot's: left / right |
| `TURRET_KP` | | | | |
| `TURRET_KD` | | | | |
| `TURRET_MAX_POWER` | | | | |
| Crosshair (blue / red pipeline) | | | | |
| `GATE_SINGLE_SHOT_MS` | | | | |
| `MIN_LAUNCH_RPM` | | | | |
| `FLYWHEEL_RPM_TOLERANCE` | | | | |
| `TURRET_AIM_TOLERANCE_DEG` | | | | |
| `FLYWHEEL_IDLE_RPM` | | | | |
| Shot table (`shot_table.json`) | rows: | | | spots: |
| `AUTO_TURRET_START_DEG` / `AUTO_SHOOT_SECONDS` | | | | |
| Auto park (inches or seconds) | | | | Pedro / timers: |

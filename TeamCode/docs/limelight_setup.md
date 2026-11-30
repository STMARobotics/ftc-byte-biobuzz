# Limelight 3A Setup for the Turret Shooter

This guide covers setting up the Limelight camera itself, before and alongside the code in `turret_shoot_command.md`. Most of it happens in the Limelight's **web interface** and on the **Driver Station**, not in Java.

Work through it **in order**. The shot table and the turret both depend on the camera being set up the same way every time, so write down every setting you choose.

**Two things to look up before you start:**
- The **AprilTag IDs** on each alliance's goal, and the **tag size**. Both are in the BIOBUZZ game manual.
- The **current Limelight documentation** for FTC (docs.limelightvision.io). Menus and addresses can change with firmware updates. If a step here doesn't match what you see, the Limelight docs win.

---

<a id="mounting"></a>
## 1. Mounting the camera

- **It rides on the turret**, so it turns with the shooter. That's why `tx` tells the turret how much further to turn.
- **Mount it rigidly.** If it can wobble or shift, `tx` and `ty` change, and the turret aims off and the shot table stops working.
- **Point it the same way as the shooter**, as closely as you can. Small differences can be fixed with the crosshair (section 6).
- **Tilt it so the goal's tags are in the middle of the image** from your usual shooting distances.
- **Once the shot table is built, don't change the mount, the tilt, or the crosshair's up/down position.** The table is keyed on `ty`, so moving the camera up or down makes every row wrong. If you have to change any of these, rebuild the table.

<a id="wiring"></a>
## 2. Wiring

- Plug the Limelight into a **USB 3.0 port on the Control Hub**. It's powered over USB, so no other power cable is needed.
- Use a short, strain-relieved cable.
- **Leave enough slack for the turret's full range**, -135° to 225°. Turn the turret by hand through its whole range with the robot off, and check that the cable never pulls tight or snags. This is one of the reasons the turret has angle limits.

<a id="firmware"></a>
## 3. Firmware

- Update to the latest Limelight OS **before** setting anything up.
- **A firmware update can reset the pipelines.** Always download your pipeline files first (section 8), so you can load them back.

<a id="robot-config"></a>
## 4. Robot configuration

1. On the Driver Station, open **Configure Robot** and scan. The Limelight should appear.
2. Give it **exactly** the name the code uses. In `globals/Constants.java`, `LIMELIGHT` is `"Limelight"` (capital L). The name in the configuration must match exactly, including capitals.
3. Save the configuration.

<a id="web-interface"></a>
## 5. Opening the web interface

- **On the bench:** plug the Limelight into a laptop over USB and open `http://limelight.local:5801` in a browser.
- **On the robot:** connect the laptop to the Control Hub's Wi-Fi, and use the address given in Limelight's FTC docs.

<a id="pipelines"></a>
## 6. Pipelines

The robot code uses two pipelines, one per alliance. The numbers must match `BLUE_PIPELINE` and `RED_PIPELINE` in `Constants.java`:

| Pipeline | Name | Used when |
|---|---|---|
| 0 | `blue-goal` | `ALLIANCE_COLOR` is blue |
| 1 | `red-goal` | `ALLIANCE_COLOR` is red |

### Set up pipeline 0 (blue)

1. Select pipeline 0, rename it `blue-goal`, and set the type to **AprilTag (Fiducial)**.
2. Set the **tag family** to `36h11`.
3. Enter the **tag size** from the game manual.
4. Set the **ID filter** to the **blue goal's tag ID(s) only**. This is what makes the pipeline ignore red's tags and any other tags on the field.
5. **Input settings:**
   - Keep the image **bright and sharp**, so tags are easy to read.
   - Keep the exposure **short enough that the tags don't blur while the turret turns**. Watch the camera view while turning the turret and lower the exposure if the tags smear.
   - Choose a resolution and frame rate. A higher frame rate means the turret gets new frames more often. Check the Limelight docs for the trade-offs.
6. **Crosshair:** see the next section.
7. Save the pipeline.

### Set up pipeline 1 (red)

Copy pipeline 0 into slot 1, rename it `red-goal`, and change **only** the ID filter to the red goal's tag ID(s). Everything else should match, so both alliances shoot the same way.

### If more than one tag is in view

The ID filter means each pipeline only reports its own alliance's tags. If more than one of those is in view at once, the **code** picks the closest (the one that looks biggest) and sticks with it while it's in view. You don't need to set a sort order in the pipeline for this. See Task 4 in `turret_shoot_command.md`.

<a id="crosshair"></a>
## 7. Crosshair

`tx` and `ty` are measured from the **crosshair**, so `tx` = 0 means "the target is on the crosshair". The turret aims by making `tx` 0, so **the crosshair must mark where the shooter actually shoots**.

1. Point the turret at a tag from a normal shooting distance, so that a shot would go straight at it. Use the turret calibration OpMode (Task 7 in the design doc) to turn it.
2. In the web interface, move the crosshair **left or right** until it sits on the tag.
3. Test by shooting. If balls go consistently left or right, nudge the crosshair the same way and test again.
4. Do the same for both pipelines.

Only adjust the crosshair **left and right** for aiming. Moving it up or down changes `ty`, which would break the shot table.

<a id="backup"></a>
## 8. Save and back up

- **Download each pipeline file** from the web interface and **commit them to the team GitHub**, next to the code.
- Do this every time you change a pipeline. If firmware resets the camera, or you swap to a spare Limelight, you can load the files back and get exactly the same behavior.

<a id="testing"></a>
## 9. Testing it

1. **Start with the SDK's sample.** The FTC SDK includes a Limelight test OpMode, `SensorLimelight3A`, in the samples folder. Copy it into TeamCode and change the device name it uses to match your configuration (the sample uses `"limelight"`; ours is `"Limelight"`). It shows each tag's ID and angles on telemetry.
2. **Check each pipeline:** switch to pipeline 0 and hold up each alliance's tags. Only blue's should be reported. Then do the same for pipeline 1.
3. **Check the robot code:** run the Limelight check in Task 4 of the design doc.

**Remember:** the code must call `start()` on the Limelight, or it never gets any results.

<a id="alliance"></a>
## 10. Choosing the alliance

The code picks the pipeline from `ALLIANCE_COLOR` in `Constants.java`. Right now it's fixed to blue, so the team needs a way to set it before each match. Options:

- **Separate OpModes** for each alliance, such as "Red Auto" and "Blue Auto", that set `ALLIANCE_COLOR` before `Robot.init`. Because `ALLIANCE_COLOR` is static, the choice carries from auto into TeleOp.
- **A choice during init:** before pressing start, the driver presses a button to pick red or blue, and telemetry shows the current choice.

*(To be decided by the team.)* Whichever you choose, the pipeline must be switched **after** the alliance is set.

<a id="troubleshooting"></a>
## 11. Troubleshooting

| Problem | Check |
|---|---|
| No results at all | Is `start()` being called? Does the configuration name match the code exactly? Is the Limelight powered (lights on)? |
| Sees the wrong alliance's tags | Is the right pipeline selected for `ALLIANCE_COLOR`? Is the ID filter set in that pipeline? |
| Turret aims slightly off to one side | Adjust the crosshair left or right (section 7). |
| Turret turns **away** from the target | The sign of `tx` is backwards for your turret. Flip it in the turret code (Task 6). |
| Shots land short or long after a change | Did the camera mount, tilt or crosshair height change? If so, rebuild the shot table. |
| Tags blur while the turret turns | Lower the exposure (section 6). |
| Wrong results just after switching pipelines | The code should ignore frames from the old pipeline (Task 4, step 2). |
| Pipelines disappeared | A firmware update may have reset them. Load the backed-up files (section 8). |

<a id="checklist"></a>
## Checklist

- [ ] Camera mounted rigidly on the turret, pointing with the shooter
- [ ] Cable has slack through the full turret range
- [ ] Firmware updated
- [ ] Configured on the Driver Station with the name `Limelight`
- [ ] Pipeline 0 `blue-goal`: AprilTag, 36h11, tag size, blue ID filter
- [ ] Pipeline 1 `red-goal`: same, with red ID filter
- [ ] Crosshair set left/right on both pipelines, and tested by shooting
- [ ] Pipeline files downloaded and committed to GitHub
- [ ] Tested with `SensorLimelight3A` and the Task 4 check
- [ ] Team has decided how to choose the alliance

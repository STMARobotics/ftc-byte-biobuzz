package org.firstinspires.ftc.teamcode.pedroPathing.Procedures;

import com.pedropathing.ivy.Scheduler;
import com.pedropathing.tuning.autotune.Inputs;
import com.pedropathing.tuning.autotune.Procedure;
import com.pedropathing.tuning.autotune.TuningOpMode;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.internal.system.AppUtil;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;
import org.firstinspires.ftc.teamcode.subsystems.Gate;
import org.firstinspires.ftc.teamcode.subsystems.Hood;
import org.firstinspires.ftc.teamcode.subsystems.Limelight;
import org.firstinspires.ftc.teamcode.subsystems.Shooter;
import org.firstinspires.ftc.teamcode.subsystems.Turret;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Shot Table Tuner (design doc Task 8 "Filling the table", task list T16).
 *
 * Runs in Pedro's AutoTune web page (http://192.168.43.1:10158 while connected to the robot's Wi-Fi).
 * At each shooting spot it tries an RPM and hood position, fires ONE ball, and asks whether it scored.
 * Good shots become rows of the shot table. At the end it shows the whole table as JSON, ready to paste
 * into TeamCode/src/main/assets/shot_table.json.
 *
 * It needs Shooter, Hood, Gate, Limelight and Turret tracking to be finished (tasks T06-T10).
 */
public class ShotTableTuner extends Procedure {

    /** Highest RPM the page will accept. A bare goBILDA/REV motor tops out around 6000 RPM. */
    private static final double MAX_TEST_RPM = 6000.0;

    /** One good shot: the Limelight's smoothed ty when it was fired, and the settings that scored. */
    private static class Row {
        final double ty;
        final double rpm;
        final double hood;

        Row(double ty, double rpm, double hood) {
            this.ty = ty;
            this.rpm = rpm;
            this.hood = hood;
        }
    }

    public ShotTableTuner() {
        super("Shot Table Tuner",
                "Builds the shot table: at each spot, try an RPM and hood position, fire one ball, "
                        + "and keep the settings that score. Shows the finished table as JSON.");
    }

    @Override
    public void run() throws InterruptedException {
        // Which alliance? It picks the Limelight pipeline.
        Inputs setup = inputs("Setup", "Which alliance's tags should the Limelight look for?");
        Inputs.Field<Constants.AllianceColor> alliance =
                setup.e("Alliance", Constants.AllianceColor.class).withDefault(Constants.ALLIANCE_COLOR);
        awaitInputs(setup);

        List<Row> rows = new ArrayList<>();
        // Starting guesses. After each try, the next form starts from the last numbers used.
        double lastRpm = Constants.MIN_LAUNCH_RPM;
        double lastHood = Constants.HOOD_HOME;
        int spot = 1;

        boolean tuneAnotherSpot = true;
        while (tuneAnotherSpot) {
            boolean scored = false;
            while (!scored) {
                // 1. Ask for the settings to try.
                Inputs settings = inputs("Spot " + spot + ": settings to try",
                        "Choose a flywheel RPM and a hood position for this test shot.");
                Inputs.Field<Double> rpm = settings.d("Flywheel RPM")
                        .min(0.0).max(MAX_TEST_RPM).withDefault(lastRpm);
                Inputs.Field<Double> hood = settings.d("Hood position (0 to 1)")
                        .min(Constants.HOOD_MIN).max(Constants.HOOD_MAX).withDefault(lastHood);
                awaitInputs(settings);
                lastRpm = rpm.get();
                lastHood = hood.get();

                // 2. Run one test shot on the robot.
                Double shotTy = runOpMode(new TestShotOpMode(alliance.get(), lastRpm, lastHood));
                if (shotTy == null) {
                    confirmation("No shot recorded",
                            "No ball was fired, so nothing was recorded. Try again at the same spot.");
                    continue;
                }

                // 3. Did it score?
                Inputs check = inputs("Spot " + spot + ": result",
                        String.format("Fired at ty = %.2f with %.0f RPM and hood %.2f.", shotTy, lastRpm, lastHood));
                Inputs.Field<Boolean> didScore = check.b("Did it score?").withDefault(true);
                awaitInputs(check);

                if (didScore.get()) {
                    rows.add(new Row(shotTy, lastRpm, lastHood));
                    scored = true;
                }
                // If it missed, loop back and try new numbers at the same spot.
            }

            // 4. Another spot?
            Inputs next = inputs("Next", rows.size() + " row(s) recorded so far.");
            Inputs.Field<Boolean> another = next.b("Tune another spot?").withDefault(true);
            awaitInputs(next);
            tuneAnotherSpot = another.get();
            spot++;
        }

        if (rows.isEmpty()) {
            abort("No rows were recorded, so there's no table to show.");
            return;
        }

        // 5. Show the finished table, sorted by ty, in the shot_table.json format.
        rows.sort(Comparator.comparingDouble(r -> r.ty));
        String json = toJson(rows);

        result("Rows recorded", rows.size());
        result("Saved backup", saveBackup(json));
        code(Language.JSON, json);
    }

    /** Builds the text for shot_table.json: {"key": "ty", "rows": [{"ty", "rpm", "hood"}, ...]}. */
    private static String toJson(List<Row> rows) {
        try {
            JSONArray array = new JSONArray();
            for (Row r : rows) {
                JSONObject row = new JSONObject();
                row.put("ty", round(r.ty, 2));
                row.put("rpm", round(r.rpm, 0));
                row.put("hood", round(r.hood, 3));
                array.put(row);
            }
            JSONObject table = new JSONObject();
            table.put("key", "ty");
            table.put("rows", array);
            return table.toString(2);
        } catch (JSONException e) {
            // Only happens for numbers JSON can't hold (like NaN), which the page doesn't allow.
            throw new RuntimeException("Couldn't build the shot table JSON", e);
        }
    }

    /** Saves a copy on the robot, in case the web page gets closed by mistake. */
    private static String saveBackup(String json) {
        File file = new File(AppUtil.FIRST_FOLDER, "shot_table_tuned.json");
        try (FileWriter writer = new FileWriter(file)) {
            writer.write(json);
            return file.getAbsolutePath();
        } catch (IOException e) {
            return "Couldn't save: " + e.getMessage();
        }
    }

    private static double round(double value, int places) {
        double scale = Math.pow(10, places);
        return Math.round(value * scale) / scale;
    }
}

/**
 * One test shot. The turret tracks the target, the flywheel and hood go to the settings being tested,
 * and the operator fires one ball with gamepad 1 A once telemetry says READY.
 * Returns the smoothed ty at the moment of the shot, or null if no ball was fired.
 */
class TestShotOpMode extends TuningOpMode<Double> {
    private final Constants.AllianceColor alliance;
    private final double rpm;
    private final double hood;

    TestShotOpMode(Constants.AllianceColor alliance, double rpm, double hood) {
        super("Test Shot",
                String.format("Test shot at %.0f RPM, hood %.2f. ", rpm, hood)
                        + "The turret must be at home if this is the first OpMode since the robot app started. "
                        + "Point the robot at the target. When the Driver Station says READY, press A on "
                        + "gamepad 1 to fire one ball, then press Stop on this page.",
                true);
        this.alliance = alliance;
        this.rpm = rpm;
        this.hood = hood;
    }

    @Override
    protected Double runTuningOpMode() throws InterruptedException {
        Constants.OP_MODE_TYPE = Constants.OpModeType.TELEOP;
        Scheduler.reset();
        // The subsystems' periodic commands write telemetry through Robot,
        // so Robot needs this OpMode's telemetry even though we don't call Robot.init.
        Robot.getInstance().telemetry = telemetry;

        // Make the parts the same way Robot does: the Limelight first, so the turret can be given it.
        Limelight limelight = new Limelight(hardwareMap);
        Turret turret = new Turret(hardwareMap, limelight);
        Shooter shooter = new Shooter(hardwareMap);
        Hood hoodServo = new Hood(hardwareMap);
        Gate gate = new Gate(hardwareMap);

        limelight.pipelineSwitcher(alliance == Constants.AllianceColor.RED
                ? Constants.RED_PIPELINE : Constants.BLUE_PIPELINE);

        Scheduler.schedule(limelight.periodic(), turret.periodic(), shooter.periodic(),
                turret.trackCommand());

        Double shotTy = null;
        boolean fired = false;
        boolean gateOpen = false;
        boolean lastA = false;
        ElapsedTime gateTimer = new ElapsedTime();

        waitForStart();

        try {
            gate.close();
            shooter.setRPM(rpm);
            hoodServo.setPosition(hood);

            while (opModeIsActive()) {
                Scheduler.execute();

                boolean ready = turret.isAimed() && shooter.isFlywheelReady() && hoodServo.isAtTarget();

                // Fire one ball on a fresh press of A, only when everything is ready.
                boolean aPressed = gamepad1.a && !lastA;
                lastA = gamepad1.a;
                if (aPressed && !fired) {
                    if (ready) {
                        shotTy = limelight.getFilteredTy();
                        gate.open();
                        gateOpen = true;
                        gateTimer.reset();
                        fired = true;
                    } else {
                        telemetry.addLine("Not ready yet");
                    }
                }

                // Close the gate again after one ball has gone through.
                if (gateOpen && gateTimer.milliseconds() > Constants.GATE_SINGLE_SHOT_MS) {
                    gate.close();
                    gateOpen = false;
                }

                telemetry.addData("Status", fired ? "Shot fired. Press Stop on the web page."
                        : (ready ? "READY: press A to fire" : "waiting..."));
                telemetry.addData("Smoothed ty", "%.2f", limelight.getFilteredTy());
                telemetry.addData("Target RPM", "%.0f", rpm);
                telemetry.addData("Actual RPM", "%.0f", shooter.getCurrentRPMs());
                telemetry.addData("Turret locked", turret.isLocked());
                telemetry.addData("Turret aimed", turret.isAimed());
                telemetry.addData("Flywheel ready", shooter.isFlywheelReady());
                telemetry.addData("Hood at target", hoodServo.isAtTarget());
                telemetry.update();
            }
        } finally {
            // Always leave things safe, even if the OpMode is stopped or interrupted.
            gate.close();
            shooter.stop();   // stop the wheel between test shots
            turret.hold();
            Scheduler.reset();
        }

        return shotTy;
    }
}

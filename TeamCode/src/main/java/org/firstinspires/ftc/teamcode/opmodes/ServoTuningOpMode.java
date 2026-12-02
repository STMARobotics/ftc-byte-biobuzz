package org.firstinspires.ftc.teamcode.opmodes;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.util.Range;

import org.firstinspires.ftc.teamcode.globals.Constants;

import java.util.ArrayList;
import java.util.List;

/**
 * Servo Tuning (task T04).
 *
 * A small TeleOp for finding servo positions safely, such as GATE_OPEN, GATE_CLOSED, HOOD_HOME,
 * HOOD_MIN and HOOD_MAX. It talks to the servos directly, so it works before any subsystem code is done.
 *
 * Safety: a servo doesn't move until you ENABLE it. Until then this OpMode sends it nothing.
 * Nudge in small steps and stop before anything presses against the robot.
 *
 * Controls (gamepad 1):
 *   Dpad left / right  choose which servo
 *   A                  enable the chosen servo (sends its position from then on)
 *   B                  disable the chosen servo (stops sending; the servo holds where it is)
 *   Dpad up / down     nudge the chosen servo by 0.01
 *   Right / left bumper nudge by 0.05
 *   Write the numbers you find into Constants.java.
 */
@TeleOp(name = "Servo Tuning", group = "Tuning")
public class ServoTuningOpMode extends LinearOpMode {

    private static final double SMALL_STEP = 0.01;
    private static final double BIG_STEP = 0.05;

    /** One servo we can tune: its name in the robot configuration, and what we know about it. */
    private static class TunableServo {
        final String configName;
        final Servo servo;          // null if it isn't in the robot configuration
        double position;            // the position we'll send (0 to 1)
        boolean enabled = false;    // false = don't send anything yet

        TunableServo(String configName, Servo servo, double startPosition) {
            this.configName = configName;
            this.servo = servo;
            this.position = startPosition;
        }
    }

    @Override
    public void runOpMode() throws InterruptedException {
        // Every servo we might want to tune. The starting position is the current constant,
        // so the first time you enable a servo it goes to the value already in Constants.
        List<TunableServo> servos = new ArrayList<>();
        addServo(servos, Constants.GATE_SERVO, Constants.GATE_CLOSED);
        addServo(servos, Constants.HOOD_SERVO, Constants.HOOD_HOME);
        addServo(servos, Constants.KICKER_SERVO, Constants.KICKER_STORED);

        int selected = 0;

        // Last loop's button states, so each press only counts once.
        boolean lastLeft = false, lastRight = false, lastUp = false, lastDown = false;
        boolean lastLeftBumper = false, lastRightBumper = false, lastA = false, lastB = false;

        telemetry.addLine("Servo Tuning ready. Servos don't move until you press A.");
        telemetry.update();
        waitForStart();

        while (opModeIsActive()) {
            TunableServo current = servos.get(selected);

            // Choose a servo (left / right).
            if (gamepad1.dpad_right && !lastRight) selected = (selected + 1) % servos.size();
            if (gamepad1.dpad_left && !lastLeft) selected = (selected + servos.size() - 1) % servos.size();
            current = servos.get(selected);

            // Enable / disable the chosen servo.
            if (gamepad1.a && !lastA && current.servo != null) current.enabled = true;
            if (gamepad1.b && !lastB) current.enabled = false;

            // Nudge the chosen servo.
            double change = 0;
            if (gamepad1.dpad_up && !lastUp) change += SMALL_STEP;
            if (gamepad1.dpad_down && !lastDown) change -= SMALL_STEP;
            if (gamepad1.right_bumper && !lastRightBumper) change += BIG_STEP;
            if (gamepad1.left_bumper && !lastLeftBumper) change -= BIG_STEP;
            current.position = Range.clip(current.position + change, 0.0, 1.0);

            // Only send positions to enabled servos.
            for (TunableServo s : servos) {
                if (s.enabled && s.servo != null) {
                    s.servo.setPosition(s.position);
                }
            }

            // Remember the buttons for next loop.
            lastLeft = gamepad1.dpad_left;
            lastRight = gamepad1.dpad_right;
            lastUp = gamepad1.dpad_up;
            lastDown = gamepad1.dpad_down;
            lastLeftBumper = gamepad1.left_bumper;
            lastRightBumper = gamepad1.right_bumper;
            lastA = gamepad1.a;
            lastB = gamepad1.b;

            // Telemetry.
            telemetry.addData("Selected", current.configName);
            if (current.servo == null) {
                telemetry.addLine("  NOT FOUND in the robot configuration");
            } else {
                telemetry.addData("  Position", "%.2f", current.position);
                telemetry.addData("  Enabled", current.enabled ? "yes (moving)" : "no, press A to enable");
            }
            telemetry.addLine();
            telemetry.addLine("All servos:");
            for (TunableServo s : servos) {
                String state = (s.servo == null) ? "not configured"
                        : String.format("%.2f %s", s.position, s.enabled ? "" : "(off)");
                telemetry.addData("  " + s.configName, state);
            }
            telemetry.addLine();
            telemetry.addLine("Dpad L/R: choose   A: enable   B: disable");
            telemetry.addLine("Dpad U/D: +/-0.01   Bumpers: +/-0.05");
            telemetry.update();
        }
    }

    /** Adds a servo to the list. If it isn't in the robot configuration, it's listed but can't be enabled. */
    private void addServo(List<TunableServo> servos, String configName, double startPosition) {
        Servo servo = hardwareMap.tryGet(Servo.class, configName);
        servos.add(new TunableServo(configName, servo, startPosition));
    }
}

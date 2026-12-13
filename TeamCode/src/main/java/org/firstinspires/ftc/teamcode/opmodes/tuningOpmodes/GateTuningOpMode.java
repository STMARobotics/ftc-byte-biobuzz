package org.firstinspires.ftc.teamcode.opmodes.tuningOpmodes;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.Servo;
import com.qualcomm.robotcore.hardware.VoltageSensor;
import com.qualcomm.robotcore.util.Range;

import org.firstinspires.ftc.teamcode.globals.Constants;

/**
 * Flywheel Tuning: finds the feedforward numbers FLYWHEEL_KS and FLYWHEEL_KV.
 *
 * It runs the flywheel at a fixed power that you choose and shows the speed it reaches.
 * It talks to the motor directly, so it works before the Shooter class is done.
 * (FLYWHEEL_KP is tuned later, with the Shooter class, once it holds a target RPM.)
 *
 * How to use it:
 *   1. KS: start from 0 and raise the power slowly with dpad up. The power where the wheel
 *      JUST starts turning is KS.
 *   2. KV: run at about 0.8 power and wait for the RPM to settle. Write down the "KV estimate".
 *      Do it again at about 0.5. The two should be close; use their average.
 *   Write the numbers into Constants.java.
 *
 * Controls (gamepad 1):
 *   A                  start / stop the wheel (stop = power 0, it coasts)
 *   Dpad up / down     power +/- 0.01
 *   Right / left bumper power +/- 0.05
 *   B                  set power back to 0
 */
//@TeleOp(name = "gate Tuning", group = "Tuning")
public class GateTuningOpMode extends LinearOpMode {

    private static final double SMALL_STEP = 0.01;
    private static final double BIG_STEP = 0.05;

    @Override
    public void runOpMode() throws InterruptedException {
        Servo gate = hardwareMap.get(Servo.class, Constants.GATE_SERVO);

        VoltageSensor battery = hardwareMap.voltageSensor.iterator().next();

        double position = .5;
        boolean running = false;
        boolean lastA = false, lastB = false, lastUp = false, lastDown = false;
        boolean lastLeftBumper = false, lastRightBumper = false;

        telemetry.addLine("Servo Tuning ready. Press A to start the wheel.");
        telemetry.update();
        waitForStart();

        try {
            while (opModeIsActive()) {
                // Buttons (each press counts once).
                if (gamepad1.a && !lastA) running = !running;
                if (gamepad1.b && !lastB) position = 0;
                if (gamepad1.dpad_up && !lastUp) position += SMALL_STEP;
                if (gamepad1.dpad_down && !lastDown) position -= SMALL_STEP;
                if (gamepad1.right_bumper && !lastRightBumper) position += BIG_STEP;
                if (gamepad1.left_bumper && !lastLeftBumper) position -= BIG_STEP;
                position = Range.clip(position, 0, 1.0);

                lastA = gamepad1.a;
                lastB = gamepad1.b;
                lastUp = gamepad1.dpad_up;
                lastDown = gamepad1.dpad_down;
                lastLeftBumper = gamepad1.left_bumper;
                lastRightBumper = gamepad1.right_bumper;

                gate.setPosition(running ? position : .5);

                // Speed: encoder ticks per second -> RPM.
                double volts = battery.getVoltage();

                telemetry.addData("Running", running ? "YES" : "no (press A)");
                telemetry.addData("Postion", "%.2f", position);
                telemetry.addData("Servo Position", "%.2f", gate.getPosition());
                telemetry.addData("Battery", "%.2f V", volts);
                telemetry.addLine();
                telemetry.addLine();
                telemetry.addLine("A: start/stop   B: power 0");
                telemetry.addLine("Dpad U/D: +/-0.01   Bumpers: +/-0.05");
                telemetry.update();
            }
        } finally {
            // Always let the wheel coast down when the OpMode ends.
            gate.setPosition(0);
        }
    }

    /**
     * Flywheel Tuning: finds the feedforward numbers FLYWHEEL_KS and FLYWHEEL_KV.
     *
     * It runs the flywheel at a fixed power that you choose and shows the speed it reaches.
     * It talks to the motor directly, so it works before the Shooter class is done.
     * (FLYWHEEL_KP is tuned later, with the Shooter class, once it holds a target RPM.)
     *
     * How to use it:
     *   1. KS: start from 0 and raise the power slowly with dpad up. The power where the wheel
     *      JUST starts turning is KS.
     *   2. KV: run at about 0.8 power and wait for the RPM to settle. Write down the "KV estimate".
     *      Do it again at about 0.5. The two should be close; use their average.
     *   Write the numbers into Constants.java.
     *
     * Controls (gamepad 1):
     *   A                  start / stop the wheel (stop = power 0, it coasts)
     *   Dpad up / down     power +/- 0.01
     *   Right / left bumper power +/- 0.05
     *   B                  set power back to 0
     */
    @TeleOp(name = "hood Tuning", group = "Tuning")
    public static class HoodTuningOpMode extends LinearOpMode {

        private static final double SMALL_STEP = 0.01;
        private static final double BIG_STEP = 0.05;
        /** How much to smooth the RPM reading (0 to 1). Smaller is smoother. */

        @Override
        public void runOpMode() throws InterruptedException {
            Servo hood = hardwareMap.get(Servo.class, Constants.HOOD_SERVO);
            // We set the power ourselves. The encoder still counts in this mode.
            // Coast at zero power, so stopping doesn't slam the wheel.

            VoltageSensor battery = hardwareMap.voltageSensor.iterator().next();

            double position = 0;
            boolean running = false;
            boolean lastA = false, lastB = false, lastUp = false, lastDown = false;
            boolean lastLeftBumper = false, lastRightBumper = false;

            telemetry.addLine("Servo Tuning ready. Press A to start the wheel.");
            telemetry.update();
            waitForStart();

            try {
                while (opModeIsActive()) {
                    hood.scaleRange(0, 1.0);

                    // Buttons (each press counts once).
                    if (gamepad1.a && !lastA) running = !running;
                    if (gamepad1.b && !lastB) position = 0;
                    if (gamepad1.dpad_up && !lastUp) position += SMALL_STEP;
                    if (gamepad1.dpad_down && !lastDown) position -= SMALL_STEP;
                    if (gamepad1.right_bumper && !lastRightBumper) position += BIG_STEP;
                    if (gamepad1.left_bumper && !lastLeftBumper) position -= BIG_STEP;
                    // Never negative: the flywheel should never be driven backwards.
                    position = Range.clip(position, 0, 1.0);

                    lastA = gamepad1.a;
                    lastB = gamepad1.b;
                    lastUp = gamepad1.dpad_up;
                    lastDown = gamepad1.dpad_down;
                    lastLeftBumper = gamepad1.left_bumper;
                    lastRightBumper = gamepad1.right_bumper;

                    hood.setPosition(running ? position : 0);

                    // Speed: encoder ticks per second -> RPM.
                    double volts = battery.getVoltage();

                    telemetry.addData("Running", running ? "YES" : "no (press A)");
                    telemetry.addData("Postion", "%.2f", position);
                    telemetry.addData("Battery", "%.2f V", volts);
                    telemetry.addLine();
                    telemetry.addLine();
                    telemetry.addLine("A: start/stop   B: power 0");
                    telemetry.addLine("Dpad U/D: +/-0.01   Bumpers: +/-0.05");
                    telemetry.update();
                }
            } finally {
                // Always let the wheel coast down when the OpMode ends.
                hood.setPosition(0);
            }
        }
    }
}

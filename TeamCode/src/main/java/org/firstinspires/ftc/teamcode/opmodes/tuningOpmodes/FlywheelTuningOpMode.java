package org.firstinspires.ftc.teamcode.opmodes.tuningOpmodes;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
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
//@TeleOp(name = "Flywheel Tuning", group = "Tuning")
public class FlywheelTuningOpMode extends LinearOpMode {

    private static final double SMALL_STEP = 0.01;
    private static final double BIG_STEP = 0.05;
    /** How much to smooth the RPM reading (0 to 1). Smaller is smoother. */
    private static final double RPM_SMOOTHING = 0.1;

    @Override
    public void runOpMode() throws InterruptedException {
        DcMotorEx flywheel = hardwareMap.get(DcMotorEx.class, Constants.FLYWHEEL_MOTOR);
        // Same direction as the Shooter class, so positive power spins the wheel the right way
        // and the RPM reads positive.
        flywheel.setDirection(DcMotorSimple.Direction.REVERSE);
        // We set the power ourselves. The encoder still counts in this mode.
        flywheel.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        // Coast at zero power, so stopping doesn't slam the wheel.
        flywheel.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        flywheel.setPower(0);

        VoltageSensor battery = hardwareMap.voltageSensor.iterator().next();

        double power = 0;
        boolean running = false;
        double smoothedRpm = 0;

        boolean lastA = false, lastB = false, lastUp = false, lastDown = false;
        boolean lastLeftBumper = false, lastRightBumper = false;

        telemetry.addLine("Flywheel Tuning ready. Press A to start the wheel.");
        telemetry.update();
        waitForStart();

        try {
            while (opModeIsActive()) {
                // Buttons (each press counts once).
                if (gamepad1.a && !lastA) running = !running;
                if (gamepad1.b && !lastB) power = 0;
                if (gamepad1.dpad_up && !lastUp) power += SMALL_STEP;
                if (gamepad1.dpad_down && !lastDown) power -= SMALL_STEP;
                if (gamepad1.right_bumper && !lastRightBumper) power += BIG_STEP;
                if (gamepad1.left_bumper && !lastLeftBumper) power -= BIG_STEP;
                // Never negative: the flywheel should never be driven backwards.
                power = Range.clip(power, 0.0, 1.0);

                lastA = gamepad1.a;
                lastB = gamepad1.b;
                lastUp = gamepad1.dpad_up;
                lastDown = gamepad1.dpad_down;
                lastLeftBumper = gamepad1.left_bumper;
                lastRightBumper = gamepad1.right_bumper;

                flywheel.setPower(running ? power : 0);

                // Speed: encoder ticks per second -> RPM.
                double rpm = flywheel.getVelocity() * 60.0 / Constants.FLYWHEEL_TICKS_PER_REV;
                smoothedRpm += RPM_SMOOTHING * (rpm - smoothedRpm);
                double volts = battery.getVoltage();

                telemetry.addData("Running", running ? "YES" : "no (press A)");
                telemetry.addData("Power", "%.2f", power);
                telemetry.addData("RPM (smoothed)", "%.0f", smoothedRpm);
                telemetry.addData("RPM (raw)", "%.0f", rpm);
                telemetry.addData("Battery", "%.2f V", volts);
                telemetry.addLine();

                if (running && smoothedRpm > 100) {
                    // KV = (power - KS) / RPM. Power is first scaled to the nominal battery
                    // voltage, so the answer doesn't depend on how charged the battery is.
                    double nominalPower = power * volts / Constants.FLYWHEEL_NOMINAL_VOLTAGE;
                    double kvEstimate = (nominalPower - Constants.FLYWHEEL_KS) / smoothedRpm;
                    telemetry.addData("KV estimate", "%.7f", kvEstimate);
                    telemetry.addLine("(uses FLYWHEEL_KS from Constants; set KS first)");
                } else {
                    telemetry.addLine("KV estimate appears once the wheel is spinning.");
                }
                telemetry.addData("Current KS / KV", "%.3f / %.7f",
                        Constants.FLYWHEEL_KS, Constants.FLYWHEEL_KV);
                telemetry.addLine();
                telemetry.addLine("A: start/stop   B: power 0");
                telemetry.addLine("Dpad U/D: +/-0.01   Bumpers: +/-0.05");
                telemetry.update();
            }
        } finally {
            // Always let the wheel coast down when the OpMode ends.
            flywheel.setPower(0);
        }
    }
}

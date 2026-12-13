package org.firstinspires.ftc.teamcode.opmodes.tuningOpmodes;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.VoltageSensor;
import com.qualcomm.robotcore.util.Range;

import org.firstinspires.ftc.teamcode.globals.Constants;

/**
 * Intake Tuning: finds a good intake power (INTAKE_SPEED).
 *
 * It runs the intake at a power that you choose. It talks to the motor directly and uses the
 * same direction as the Intake class, so positive power pulls balls in and negative pushes them out.
 *
 * How to use it:
 *   Press A, then raise the power until balls come in reliably without jamming.
 *   Write that number into Constants.java as INTAKE_SPEED.
 *
 * Controls (gamepad 1):
 *   A                  start / stop the intake (stop = power 0, it brakes)
 *   Dpad up / down     power +/- 0.01
 *   Right / left bumper power +/- 0.05
 *   B                  set power back to 0
 */
//@TeleOp(name = "Intake Tuning", group = "Tuning")
public class IntakeTuningOpMode extends LinearOpMode {

    private static final double SMALL_STEP = 0.01;
    private static final double BIG_STEP = 0.05;

    @Override
    public void runOpMode() throws InterruptedException {
        DcMotorEx intake = hardwareMap.get(DcMotorEx.class, Constants.INTAKE_MOTOR);
        // We set the power ourselves. The encoder still counts in this mode.
        intake.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        // Brake at zero power, so the intake stops right away.
        intake.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        intake.setPower(0);

        VoltageSensor battery = hardwareMap.voltageSensor.iterator().next();

        double power = 0;
        boolean running = false;
        boolean lastA = false, lastB = false, lastUp = false, lastDown = false;
        boolean lastLeftBumper = false, lastRightBumper = false;

        telemetry.addLine("Intake Tuning ready. Press A to start the intake.");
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
                // Negative power runs the intake backwards (spits balls out).
                power = Range.clip(power, -1.0, 1.0);

                lastA = gamepad1.a;
                lastB = gamepad1.b;
                lastUp = gamepad1.dpad_up;
                lastDown = gamepad1.dpad_down;
                lastLeftBumper = gamepad1.left_bumper;
                lastRightBumper = gamepad1.right_bumper;

                intake.setPower(running ? power : 0);

                double volts = battery.getVoltage();

                telemetry.addData("Running", running ? "YES" : "no (press A)");
                telemetry.addData("Power", "%.2f", power);
                telemetry.addData("Battery", "%.2f V", volts);
                telemetry.addLine();
                telemetry.addLine();
                telemetry.addLine("A: start/stop   B: power 0");
                telemetry.addLine("Dpad U/D: +/-0.01   Bumpers: +/-0.05");
                telemetry.update();
            }
        } finally {
            // Always stop the intake when the OpMode ends.
            intake.setPower(0);
        }
    }
}

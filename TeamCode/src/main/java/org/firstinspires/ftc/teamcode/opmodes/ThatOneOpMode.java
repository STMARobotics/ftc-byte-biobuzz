package org.firstinspires.ftc.teamcode.opmodes;

import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.VoltageSensor;

import org.firstinspires.ftc.teamcode.globals.Constants;

/**
 * Quick hardware test: runs the flywheel and the intake at full power together.
 *
 * Hold the right trigger to run both motors. Let go and they coast to a stop.
 * Telemetry shows the flywheel RPM and the battery voltage.
 */
@TeleOp(name = "ThatOneOpMode", group = "Tuning")
public class ThatOneOpMode extends LinearOpMode {
    /** How far the trigger must be pressed (0 to 1) to count as "held". */
    private static final double TRIGGER_THRESHOLD = 0.5;
    /** Power while running. Negative because these motors are not reversed in code. */
    private static final double RUN_POWER = -1.0;

    @Override
    public void runOpMode() throws InterruptedException {
        DcMotorEx flywheel = hardwareMap.get(DcMotorEx.class, Constants.FLYWHEEL_MOTOR);
        DcMotorEx intake = hardwareMap.get(DcMotorEx.class, Constants.INTAKE_MOTOR);
        // We set the power ourselves. The encoder still counts in this mode.
        flywheel.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        intake.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        // Coast at zero power, so stopping doesn't slam the wheel.
        flywheel.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        intake.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.FLOAT);
        flywheel.setPower(0);
        intake.setPower(0);

        VoltageSensor battery = hardwareMap.voltageSensor.iterator().next();

        telemetry.addLine("Ready. Hold the right trigger to run the flywheel and intake.");
        telemetry.update();
        waitForStart();

        try {
            while (opModeIsActive()) {
                boolean running = gamepad1.right_trigger > TRIGGER_THRESHOLD;
                double power = running ? RUN_POWER : 0;

                flywheel.setPower(power);
                intake.setPower(power);

                // Speed: encoder ticks per second -> RPM.
                double rpm = flywheel.getVelocity() * 60.0 / Constants.FLYWHEEL_TICKS_PER_REV;

                telemetry.addData("Running", "%s  power %.2f", running ? "YES" : "no", power);
                telemetry.addData("Flywheel", "%.0f RPM   Battery %.2f V", rpm, battery.getVoltage());
                telemetry.update();
            }
        } finally {
            // Always let the motors coast down when the OpMode ends.
            flywheel.setPower(0);
            intake.setPower(0);
        }
    }
}

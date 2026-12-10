package org.firstinspires.ftc.teamcode.opmodes.actualOpModes;

import com.pedropathing.ivy.Scheduler;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;

import org.firstinspires.ftc.teamcode.globals.controls.Bindings;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;

/**
 * The shared TeleOp. All the logic is here; BlueTeleOp and RedTeleOp only say which alliance
 * they are. It's abstract, so it doesn't show up on the Driver Station itself.
 */
public abstract class IvyManualOpMode extends LinearOpMode {

    /** Which alliance this OpMode is for. */
    protected abstract Constants.AllianceColor allianceColor();

    @Override
    public void runOpMode() throws InterruptedException {
        Constants.OP_MODE_TYPE = Constants.OpModeType.TELEOP;
        // Set BEFORE Robot.init, so the Limelight starts on this alliance's pipeline.
        Constants.ALLIANCE_COLOR = allianceColor();
        Scheduler.reset();

        Robot.getInstance().init(this);

        waitForStart();

        while (opModeIsActive()) {
            // Run the scheduler each loop
            Bindings.update();
            Scheduler.execute();
            telemetry.update();
        }
    }
}

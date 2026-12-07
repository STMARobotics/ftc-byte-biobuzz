package org.firstinspires.ftc.teamcode.opmodes;

import static com.pedropathing.ivy.Scheduler.schedule;

import com.pedropathing.ivy.Scheduler;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;

import org.firstinspires.ftc.teamcode.controls.Bindings;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;

/**
 * The shared Auto. All the logic is here; BlueAuto and RedAuto only say which alliance
 * they are. It's abstract, so it doesn't show up on the Driver Station itself.
 */
public abstract class IvyAutoOpMode extends LinearOpMode {

    /** Which alliance this OpMode is for. */
    protected abstract Constants.AllianceColor allianceColor();

    @Override
    public void runOpMode() throws InterruptedException {
        Constants.OP_MODE_TYPE = Constants.OpModeType.AUTO;
        // Set BEFORE Robot.init, so the Limelight starts on this alliance's pipeline.
        Constants.ALLIANCE_COLOR = allianceColor();
        Scheduler.reset();
        Robot.getInstance().init(this);

        waitForStart();

        schedule(Robot.getInstance().drive.driveForward(1.5, .5));
        while (opModeIsActive()) {
            // Run the scheduler each loop
            Bindings.update();
            Scheduler.execute();
            telemetry.update();
        }
    }
}

package org.firstinspires.ftc.teamcode.opmodes.autos;

import static com.pedropathing.ivy.Scheduler.schedule;
import static com.pedropathing.ivy.commands.Commands.instant;
import static com.pedropathing.ivy.groups.Groups.sequential;
import static org.firstinspires.ftc.teamcode.globals.Constants.AUTO_FORWARD_IN;
import static org.firstinspires.ftc.teamcode.globals.Constants.AUTO_FORWARD_S;
import static org.firstinspires.ftc.teamcode.globals.Constants.AUTO_LEFT_1_IN;
import static org.firstinspires.ftc.teamcode.globals.Constants.AUTO_LEFT_1_S;
import static org.firstinspires.ftc.teamcode.globals.Constants.AUTO_LEFT_2_IN;
import static org.firstinspires.ftc.teamcode.globals.Constants.AUTO_LEFT_2_S;
import static org.firstinspires.ftc.teamcode.globals.Constants.AUTO_SHOOT_SECONDS;
import static org.firstinspires.ftc.teamcode.globals.Constants.AUTO_TIMED_POWER;
import static org.firstinspires.ftc.teamcode.globals.Constants.AUTO_TURRET_START_DEG;
import static org.firstinspires.ftc.teamcode.globals.Constants.AUTO_USE_PEDRO;

import com.pedropathing.api.Paths;
import com.pedropathing.ivy.Command;
import com.pedropathing.ivy.Scheduler;
import com.pedropathing.math.Pose;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;

import org.firstinspires.ftc.teamcode.commands.ShootingCommandsFactory;
import org.firstinspires.ftc.teamcode.globals.controls.Bindings;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;
import org.firstinspires.ftc.teamcode.subsystems.Drive;

/**
 * The shared Auto. All the logic is here; BlueAuto and RedAuto only say which alliance
 * they are (which picks the Limelight pipeline). It's abstract, so it doesn't show up on the
 * Driver Station itself.
 *
 * STUB: the routine is
 *   1. turn the turret to AUTO_TURRET_START_DEG so the goal is in view,
 *   2. shoot for AUTO_SHOOT_SECONDS (aims with this alliance's pipeline), then put everything home,
 *   3. park: move left, then forward, then left again.
 * Parking uses Pedro Pathing and the OTOS when AUTO_USE_PEDRO is true, or timers when it's false.
 * Every number is in Constants.java and is made up until tested.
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

        Robot robot = Robot.getInstance();
//        schedule(sequential(
//                robot.turret.turnToCommand(AUTO_TURRET_START_DEG),
//                ShootingCommandsFactory.autoShootCommand(AUTO_SHOOT_SECONDS),
//                AUTO_USE_PEDRO ? parkWithPedroCommand(robot.drive) : parkOnTimersCommand(robot.drive)
//        ));

        schedule(robot.drive.driveForward(.25, .5));

        while (opModeIsActive()) {
            // Run the scheduler each loop
            Bindings.update();
            Scheduler.execute();
            telemetry.update();
        }
    }

    /**
     * Park with Pedro: left, forward, left, measured from where the robot is after shooting.
     * Pedro's directions: x is forward, y is left, heading 0 is facing forward.
     */
    private Command parkWithPedroCommand(Drive drive) {
        Pose start = new Pose(0, 0, 0);
        Pose afterLeft1 = new Pose(0, AUTO_LEFT_1_IN, 0);
        Pose afterForward = new Pose(AUTO_FORWARD_IN, AUTO_LEFT_1_IN, 0);
        Pose parked = new Pose(AUTO_FORWARD_IN, AUTO_LEFT_1_IN + AUTO_LEFT_2_IN, 0);
        return sequential(
                instant(() -> drive.setPose(start)),
                drive.followCommand(Paths.line(start, afterLeft1).constant(0)),
                drive.followCommand(Paths.line(afterLeft1, afterForward).constant(0)),
                drive.followCommand(Paths.line(afterForward, parked).constant(0)),
                instant(drive::stop)
        );
    }

    /** Park on timers: left, forward, left, each at AUTO_TIMED_POWER. Strafe + is left. */
    private Command parkOnTimersCommand(Drive drive) {
        return sequential(
                drive.driveTimedCommand(0, AUTO_TIMED_POWER, AUTO_LEFT_1_S),
                drive.driveTimedCommand(AUTO_TIMED_POWER, 0, AUTO_FORWARD_S),
                drive.driveTimedCommand(0, AUTO_TIMED_POWER, AUTO_LEFT_2_S)
        );
    }
}

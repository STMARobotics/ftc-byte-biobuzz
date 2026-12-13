package org.firstinspires.ftc.teamcode.opmodes.autos;

import static com.pedropathing.ivy.Scheduler.schedule;
import static com.pedropathing.ivy.commands.Commands.instant;
import static com.pedropathing.ivy.commands.Commands.waitMs;
import static com.pedropathing.ivy.groups.Groups.parallel;
import static com.pedropathing.ivy.groups.Groups.sequential;
import static org.firstinspires.ftc.teamcode.globals.Constants.*;

import com.pedropathing.api.Paths;
import com.pedropathing.ivy.Command;
import com.pedropathing.ivy.Scheduler;
import com.pedropathing.math.Pose;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode;

import org.firstinspires.ftc.teamcode.commands.ShootingCommandsFactory;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;
import org.firstinspires.ftc.teamcode.globals.controls.Bindings;
import org.firstinspires.ftc.teamcode.subsystems.Drive;

@Autonomous(name = "Shoot Auto", preselectTeleOp = "Main TeleOp")
public class ShootAutoOpMode extends LinearOpMode {

    @Override
    public void runOpMode() throws InterruptedException {
        Constants.OP_MODE_TYPE = Constants.OpModeType.AUTO;
        // Set BEFORE Robot.init, so the Limelight starts on this alliance's pipeline.
        Scheduler.reset();
        Robot.getInstance().init(this);

        waitForStart();

        Robot robot = Robot.getInstance();
        schedule(sequential(
                robot.drive.driveForward(.27, -.75),
                parallel(
                    robot.intake.doRunIntake(),
                    ShootingCommandsFactory.autoShootCommand(8)
                ),
                robot.intake.doStop(),
                robot.drive.driveLeft(1, -.7),
                robot.drive.driveForward(1.45, -.85),
                waitMs(300),
                robot.drive.driveLeft(.8, -.5),
                waitMs(100),
                robot.drive.driveLeft(.15, .5)
        ));



        while (opModeIsActive()) {
            // Run the scheduler each loop
            Bindings.update();
            Scheduler.execute();
            telemetry.update();
        }
    }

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

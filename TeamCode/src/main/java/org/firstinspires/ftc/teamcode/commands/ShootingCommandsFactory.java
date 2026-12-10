package org.firstinspires.ftc.teamcode.commands;

import static com.pedropathing.ivy.commands.Commands.waitMs;
import static com.pedropathing.ivy.commands.Commands.waitUntil;
import static com.pedropathing.ivy.groups.Groups.parallel;
import static com.pedropathing.ivy.groups.Groups.race;
import static com.pedropathing.ivy.groups.Groups.sequential;

import com.pedropathing.ivy.Command;

import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;
import org.firstinspires.ftc.teamcode.globals.shooting.ShotTable;

/**
 * Commands that combine several subsystems. Static methods only; never created with new.
 * See Task 9 and Appendix A.7.
 */
public final class ShootingCommandsFactory {

    private ShootingCommandsFactory() {}   // never created with new

    /** True when the turret is aimed, the flywheel is at speed and the hood is in place. */
    public static boolean readyToFire(){
        Robot r = Robot.getInstance();
        return r.turret.isAimed()
                && r.shooter.isFlywheelReady()
                && r.hood.isAtTarget();
    }

    /**
     * Runs every loop until cancelled. While the turret is locked, sets the flywheel speed and
     * hood position from the shot table. When not locked, they keep their last settings.
     */
    public static Command aimShotCommand(){
        Robot r = Robot.getInstance();
        return Command.build()
                .setExecute(() -> {
                    if (!r.turret.isLocked()) {
                        return;
                    }
                    ShotTable.ShotParams shot = r.shotTable.fetchShotParams(r.limelight.getFilteredTy());
                    r.shooter.setRPM(Math.max(shot.rpm, Constants.MIN_LAUNCH_RPM));
                    r.hood.setPosition(shot.hood);
                })
                .requiring(r.shooter, r.hood);
    }

    /** Waits until ready, then opens the gate. The gate stays open until homeCommand closes it. */
    public static Command createFeedBallsCommand(){
        Robot r = Robot.getInstance();
        return sequential(
                waitUntil(ShootingCommandsFactory::readyToFire),
                r.gate.openCommand()
        );
    }

    /** Hold the trigger: spin up, then track, aim and feed balls. See section 3.1. */
    public static Command shootCommand() {
        Robot r = Robot.getInstance();
        return sequential(
                parallel(r.gate.closeCommand(), r.shooter.spinUpCommand()),
                parallel(
                        r.turret.trackCommand(),
                        aimShotCommand(),
                        createFeedBallsCommand()
                )
        );
    }

    /** Release the trigger: close the gate, then put everything home. See section 3.2. */
    public static Command homeCommand(){
        Robot r = Robot.getInstance();
        return sequential(
                r.gate.closeCommand(),
                parallel(
                        r.shooter.idleCommand(),
                        r.hood.homeCommand(),
                        r.turret.homeCommand()
                )
        );
    }

    /** For auto: shoot for this many seconds, then go home. See section 3.3. */
    public static Command autoShootCommand(double seconds){
        return sequential(
                race(shootCommand(), waitMs(seconds * 1000)),
                homeCommand()
        );
    }
}

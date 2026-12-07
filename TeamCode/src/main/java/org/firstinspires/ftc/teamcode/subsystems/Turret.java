package org.firstinspires.ftc.teamcode.subsystems;

import static com.pedropathing.ivy.commands.Commands.instant;
import static org.firstinspires.ftc.teamcode.globals.Constants.LOST_TIMEOUT_S;
import static org.firstinspires.ftc.teamcode.globals.Constants.TURRET_AIM_TOLERANCE_DEG;
import static org.firstinspires.ftc.teamcode.globals.Constants.TURRET_HOME;
import static org.firstinspires.ftc.teamcode.globals.Constants.TURRET_KD;
import static org.firstinspires.ftc.teamcode.globals.Constants.TURRET_KI;
import static org.firstinspires.ftc.teamcode.globals.Constants.TURRET_KP;
import static org.firstinspires.ftc.teamcode.globals.Constants.TURRET_MAX_DEG;
import static org.firstinspires.ftc.teamcode.globals.Constants.TURRET_MAX_POWER;
import static org.firstinspires.ftc.teamcode.globals.Constants.TURRET_MIN_DEG;
import static org.firstinspires.ftc.teamcode.globals.Constants.TURRET_MOTOR;
import static org.firstinspires.ftc.teamcode.globals.Constants.TURRET_TICKS_PER_DEG;

import com.pedropathing.controllers.PIDController;
import com.pedropathing.ivy.Command;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.qualcomm.robotcore.util.Range;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;

/**
 * The turret has two modes, HOLD and TRACK, and a target angle. Commands change them,
 * and periodic() drives the motor toward the target. See Task 6.
 */
public class Turret {
    public enum TurretMode {HOLD, TRACK}

    /**
     * Static: kept between OpModes until the robot app restarts, so the zero from Auto
     * carries into TeleOp. See Appendix A.5.
     */
    private static boolean encoderZeroed = false;

    private final DcMotorEx turretMotor;
    private final Limelight limelight;
    private final PIDController pid = new PIDController(TURRET_KP, TURRET_KI, TURRET_KD);

    private TurretMode mode = TurretMode.HOLD;
    private double targetDeg;
    /** Timestamp of the last camera frame used. NaN means none yet. */
    private double lastFrameTime = Double.NaN;
    /** Whether the target has been seen since tracking started. */
    private boolean seenTarget = false;
    /** Restarts every time the target is seen. */
    private final ElapsedTime sinceSeen = new ElapsedTime();

    public Turret(HardwareMap hardwareMap, Limelight limelight){
        this.limelight = limelight;
        this.turretMotor = hardwareMap.get(DcMotorEx.class, TURRET_MOTOR);
        turretMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);

        boolean isAuto = Constants.OP_MODE_TYPE == Constants.OpModeType.AUTO;
        if (isAuto || !encoderZeroed) {
            // The ONLY place the turret encoder is reset. The turret must be at home right now.
            turretMotor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER);
            encoderZeroed = true;
        }
        // We do our own control, but the encoder still counts in this mode.
        turretMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);

        // Hold where we are; don't swing home when the OpMode starts.
        targetDeg = getAngleDeg();
    }

    public double getAngleDeg(){
        return turretMotor.getCurrentPosition() / TURRET_TICKS_PER_DEG;
    }

    /** Moves any angle into the safe range (-135 to 225), keeping the same direction. */
    public double wrap(double deg){
        while (deg < TURRET_MIN_DEG) deg += 360;
        while (deg >= TURRET_MAX_DEG) deg -= 360;
        return deg;
    }

    public void setTargetAngle(double deg){
        mode = TurretMode.HOLD;
        targetDeg = wrap(deg);
    }

    /** Stay where we are. */
    public void hold(){
        mode = TurretMode.HOLD;
        targetDeg = getAngleDeg();
    }

    public void startTracking(){
        mode = TurretMode.TRACK;
        seenTarget = false;
        // targetDeg is NOT changed: look where we're already pointing.
    }

    /** Called by the dpad. */
    public void usePreset(double deg){
        if (mode == TurretMode.TRACK) {
            if (!isLocked()) {
                targetDeg = wrap(deg);   // look there, still tracking
            }
            // Locked: already on the target, do nothing.
        } else {
            setTargetAngle(deg);         // turn there now, ready for the next shot
        }
    }

    public TurretMode getMode(){
        return mode;
    }

    public double getTargetDeg(){
        return targetDeg;
    }

    public boolean atTarget(){
        return Math.abs(getAngleDeg() - targetDeg) < TURRET_AIM_TOLERANCE_DEG;
    }

    public boolean isLocked(){
        return mode == TurretMode.TRACK
                && seenTarget
                && sinceSeen.seconds() < LOST_TIMEOUT_S;
    }

    /** The turret's "ready to shoot" answer. */
    public boolean isAimed(){
        return isLocked() && atTarget();
    }

    /** In TRACK mode: use each new camera frame once to move the target. See Appendix A.6. */
    private void updateTrackingTarget(){
        boolean seesTarget = limelight.hasValidTarget();
        double frameTime = limelight.getFrameTime();

        if (seesTarget && frameTime != lastFrameTime) {
            lastFrameTime = frameTime;
            // The camera turns with the turret, so tx says how much further to go.
            // If T08 showed tx is negative when the target is to the right, use minus here.
            targetDeg = wrap(getAngleDeg() + limelight.getTx());
            seenTarget = true;
            sinceSeen.reset();
        }
        // Otherwise: same frame as last time, or no target. Stay at the last aim.
    }

    /** While held: track the target. When cancelled: hold where it is. */
    public Command trackCommand(){
        return Command.build()
                .setStart(this::startTracking)
                // No setDone: it runs until something cancels it.
                .setEnd(endCondition -> hold())   // REQUIRED: stop tracking when cancelled
                .requiring(this);
    }

    /** Turns to an angle, and finishes once it gets there. Keeps holding afterwards. */
    public Command turnToCommand(double deg){
        return Command.build()
                .setStart(() -> setTargetAngle(deg))
                .setDone(this::atTarget)
                .requiring(this);
    }

    public Command homeCommand(){
        return turnToCommand(TURRET_HOME);
    }

    /** No requirement on purpose: requiring the turret would interrupt trackCommand. */
    public Command presetCommand(double degrees) {
        return instant(() -> usePreset(degrees));
    }

    /** Adds the turret's values to telemetry. Called every loop by periodic(). */
    public void addTelemetry(Telemetry telemetry, double angle, double power) {
        telemetry.addData("Turret", "%s  %.1f° → %.1f°  pwr %.2f  %s",
                mode, angle, targetDeg, power, isLocked() ? "LOCKED" : "");
    }

    /** Runs every loop with no requirements. */
    public Command periodic (){
        Robot robot = Robot.getInstance();
        return Command.build()
                .setExecute(() -> {
                    // 1. Only TRACK mode changes the target.
                    if (mode == TurretMode.TRACK) {
                        updateTrackingTarget();
                    }

                    // 2. Both modes: drive toward targetDeg, with the limits.
                    double angle = getAngleDeg();
                    // Pedro's PIDController takes the target and the ERROR.
                    double power = pid.calculate(targetDeg, targetDeg - angle);
                    power = Range.clip(power, -TURRET_MAX_POWER, TURRET_MAX_POWER);
                    // Safety: never push past the limits.
                    if (angle <= TURRET_MIN_DEG && power < 0) power = 0;
                    if (angle >= TURRET_MAX_DEG && power > 0) power = 0;
                    turretMotor.setPower(power);

                    // 3. Telemetry.
                    addTelemetry(robot.telemetry, angle, power);
                });
    }
}

package org.firstinspires.ftc.teamcode.subsystems;

import static org.firstinspires.ftc.teamcode.globals.Constants.*;

import androidx.core.content.pm.ShortcutInfoCompatSaver;
import androidx.core.math.MathUtils;

import com.pedropathing.controllers.PIDController;
import com.pedropathing.ivy.Command;
import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.util.ElapsedTime;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.globals.Robot;

public class Turret {
    private final DcMotorEx turretMotor;
    private final Limelight limelight;

    private double lastAppliedPower = 0.0;//i have no idea what this does yet

    private final PIDController pid = new PIDController(TURRET_KP,TURRET_KL,TURRET_KD);
    TurretMode mode;
    double targetDeg;
    double lastFrameTime;
    boolean seenTarget;
    ElapsedTime sinceSeen;
    boolean encoderZeroed;

    public enum TurretMode {HOLD, TRACK}
    public Turret(HardwareMap hardwareMap, Limelight limelight){
        this.turretMotor = hardwareMap.get(DcMotorEx.class, TURRET_MOTOR);
        this.limelight = limelight;
        turretMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
    }
    // sets the turret power
    public void setTurretPower(double power){
        lastAppliedPower = MathUtils.clamp(power, -TURRET_MAX_POWER, TURRET_MAX_POWER);
        turretMotor.setPower(lastAppliedPower);
    }
    //stops the turret
    public void stopTurret(){
        lastAppliedPower = 0.0;
        turretMotor.setPower(0);
    }
    //brings the turret backs to 0 or the front or really wherever we want "home to be"
    //locks the turret onto the april tags
    public  void autoLockTurret(){
        double error = limelight.getTargetOffset();
        if (Double.isNaN(error)){
            stopTurret();
        }else {
            double output = pid.calculate(error, 0.0);
            setTurretPower(output);
        }
    }

    // TODO: 11/30/26 implement me
    public void setTargetAngle(double degrees){}

    // TODO: 11/30/26 implement me
    public void hold(){}

    // TODO: 11/30/26 implement me
    public void startTracking(){}

    // TODO: 11/30/26 implement me
    public void usePreset(double deg){}

    public TurretMode getMode(){
        return this.mode;
    }

    // TODO: 11/30/26 implement me
    public double getAngleDeg(){
        return 1.0;
    }

    public double getTargetDeg(){
        return this.targetDeg;
    }

    // TODO: 11/30/26 implement me
    public boolean isLocked(){
        return true;
    }

    // TODO: 11/30/26 implement me
    public boolean isAimed(){
        return true;
    }

    // TODO: 11/30/26 implement me
    public double wrap(double deg){
        return 1.0;
    }

    // TODO: 11/30/26 implement me
    public void updateTrackingTarget(){}

    // TODO: 11/30/26 implement me
    public Command trackCommand(){
        return Command.NOOP;
    }

    // TODO: 11/30/26 implement me
    public Command turnToCommand(double deg){
        return Command.NOOP;
    }

    // TODO: 11/30/26 implement me
    public Command homeCommand(){
        return Command.NOOP;
    }

    // TODO: 11/30/26 implement me
    public Command presetCommand(double degrees) {
        return Command.NOOP;
    }

    /** Adds the turret's values to telemetry. Called every loop by periodic(). */
    public void addTelemetry(Telemetry telemetry) {
        telemetry.addLine("IMPLEMENT TURRET");
        telemetry.addData("Turret Applied Power", lastAppliedPower);
    }

    public Command periodic (){
        Robot robot = Robot.getInstance();
        return Command.build()
                .setExecute(() -> addTelemetry(robot.telemetry));
    }
}
package org.firstinspires.ftc.teamcode.subsystems;

import static com.pedropathing.ivy.commands.Commands.instant;

import com.pedropathing.ivy.Command;
import com.qualcomm.robotcore.hardware.DcMotorEx;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.HardwareMap;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;

// Give the intake the motor that powers it 
public class Intake  {
    private final DcMotorEx intake;
    private String intakeState = "stopped";

    public Intake (HardwareMap hardwareMap) {
        intake= hardwareMap.get(DcMotorEx.class, Constants.INTAKE_MOTOR);
        intake.setDirection(DcMotorEx.Direction.REVERSE);

    }
    // This runs the intake.
    public void runIntake() {
        intake.setPower(Constants.INTAKE_SPEED);
        this.intakeState = "running";

    }
    // Reverse the intake so it spits out pollen.
    public void vomit() {
        intake.setPower(-Constants.INTAKE_SPEED);
        this.intakeState = "running backwards";


    }
    // Fully stops the intake
    public void stopIntake() {
        intake.setPower(Constants.INTAKE_STOP);
        this.intakeState = "stopped";

    }

    public Command doVomit(){
        return instant(this::vomit).requiring(this);
    }

    public Command doStop(){
        return instant(this::stopIntake).requiring(this);
    }

    public Command doRunIntake(){
        return instant(this::runIntake).requiring(this);
    }
    public Command periodic () {
        return Command.build()
                .setExecute(() ->
                {
                   addTelemetry(Robot.getInstance().telemetry);
                });
    }

    public void addTelemetry(Telemetry telemetry) {
        telemetry.addData("Intake State", intakeState);
    }
}


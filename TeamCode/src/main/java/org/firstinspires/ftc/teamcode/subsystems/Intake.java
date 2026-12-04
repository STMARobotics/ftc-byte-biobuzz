package org.firstinspires.ftc.teamcode.subsystems;

import static com.pedropathing.ivy.commands.Commands.instant;

import com.pedropathing.ivy.Command;
import com.seattlesolvers.solverslib.hardware.motors.Motor;
import com.qualcomm.robotcore.hardware.HardwareMap;

import org.firstinspires.ftc.robotcore.external.Telemetry;
import org.firstinspires.ftc.teamcode.globals.Constants;
import org.firstinspires.ftc.teamcode.globals.Robot;

// Give the intake the motor that powers it 
public class Intake  {
    private final Motor intake;
    private String intakeState = "stopped";

    public Intake (HardwareMap hardwareMap) {
        intake = new Motor(hardwareMap, Constants.INTAKE_MOTOR);
        intake.setInverted(true);

    }
    // This runs the intake.
    public void runIntake() {
        intake.set(Constants.INTAKE_SPEED);

    }
    // Reverse the intake so it spits out pollen.
    public void vomit() {
        intake.set(-Constants.INTAKE_SPEED);

    }
    // Fully stops the intake
    public void stopIntake() {
        intake.set(Constants.INTAKE_STOP);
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


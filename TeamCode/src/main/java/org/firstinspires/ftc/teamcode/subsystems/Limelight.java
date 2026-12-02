package org.firstinspires.ftc.teamcode.subsystems;

import static org.firstinspires.ftc.teamcode.globals.Constants.LIMELIGHT;
import static org.firstinspires.ftc.teamcode.globals.Constants.LIMELIGHT_POLL_HZ;

import com.pedropathing.ivy.Command;
import com.pedropathing.ivy.CommandBuilder;
import com.qualcomm.hardware.limelightvision.LLResult;
import com.qualcomm.hardware.limelightvision.Limelight3A;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.qualcomm.robotcore.util.SerialNumber;
import com.seattlesolvers.solverslib.command.SubsystemBase;

import org.firstinspires.ftc.teamcode.globals.Robot;
import org.firstinspires.ftc.robotcore.external.Telemetry;

public class Limelight  {
    private final Limelight3A limelight;
    private int expectedPipeline;
    private boolean hasTarget;
    private int tagId;
    private double tx;
    private double ty;
    private double area;
    private double frameTime;
    private double filteredTy;
    private boolean hasTy;
    private ElapsedTime sinceSeen;

    public Limelight(HardwareMap hardwareMap){
        this.limelight = hardwareMap.get(Limelight3A.class, LIMELIGHT);
        limelight.setPollRateHz(LIMELIGHT_POLL_HZ);
        limelight.start();
    }
    public void pipelineSwitcher(int pipeline){
        limelight.pipelineSwitch(pipeline); // 0=blue 1=red
    }
    public double getTargetOffset(){
        LLResult result = limelight.getLatestResult();
        if (result == null || !result.isValid()){
            return Double.NaN;
        }
        return result.getTy();
    }
    public boolean hasValidTarget(){
        LLResult result = limelight.getLatestResult();
        return result != null && result.isValid();
    }

    // TODO: 11/30/26 implement me
    public int getTagId(){
        return 23;
    }

    // TODO: 11/30/26 implement me
    public double getTx(){
        return 1.0;
    }

    // TODO: 11/30/26 implement me
    public double getTy(){
        return 1.0;
    }

    // TODO: 11/30/26 implement me
    public double getFrameTime(){
        return 60;
    }

    // TODO: 11/30/26 implement me
    public double getFilteredTy(){
        return 1.1;
    }

    // TODO: 11/30/26 implement me
    public void pickTag(int tags){}

    /** Adds the Limelight's values to telemetry. Called every loop by periodic(). */
    // TODO: 11/30/26 add hasTarget, tagId, tx, ty and filteredTy once they're implemented
    public void addTelemetry(Telemetry telemetry) {
        telemetry.addLine("LIMELIGHT Needs to be IMPLEMENTED");
    }

    // TODO: 11/30/26 implement me
    public Command periodic(){
        Robot robot = Robot.getInstance();
        return Command.build()
                .setExecute(() -> addTelemetry(robot.telemetry));
    }
}

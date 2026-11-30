package org.firstinspires.ftc.teamcode.subsystems;

import static org.firstinspires.ftc.teamcode.globals.Constants.LIMELIGHT;
import static org.firstinspires.ftc.teamcode.globals.Constants.LIMELIGHT_POLL_HZ;
import static org.firstinspires.ftc.teamcode.globals.Constants.linearDistance;

import com.qualcomm.hardware.limelightvision.LLResult;
import com.qualcomm.hardware.limelightvision.Limelight3A;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.util.SerialNumber;
import com.seattlesolvers.solverslib.command.SubsystemBase;

import org.firstinspires.ftc.teamcode.globals.Robot;
import org.firstinspires.ftc.teamcode.models.Target;

public class Limelight{
    private final Limelight3A limelight;

    public Limelight(HardwareMap hardwareMap){
        this.limelight = hardwareMap.get(Limelight3A.class, LIMELIGHT);
        limelight.setPollRateHz(LIMELIGHT_POLL_HZ);
        limelight.start();
    }
    public void pipelineSwitcher(int pipeline){
        limelight.pipelineSwitch(pipeline); // 0=blue 1=red
    }
    public Target getTarget(){
        LLResult result = limelight.getLatestResult();
        if (result == null || !result.isValid()){
            if (Robot.getInstance().isBlue()){
                return getBlueResult();
            } else {
                return getRedResult();
            }
        }
        return null;
    }

    private Target getRedResult() {
        return new Target(1, 1);
    }

    private Target getBlueResult() {
        return new Target(1, 1);
    }

    public boolean hasValidTarget(){
        LLResult result = limelight.getLatestResult();
        return result != null && result.isValid();
    }

    // Code from claude on how to get the offsets

//    LLResult result = limelight.getLatestResult();

//if (result != null && result.isValid()) {
//        for (LLResultTypes.FiducialResult tag : result.getFiducialResults()) {
//            int id = tag.getFiducialId();
//            double tx = tag.getTargetXDegrees();
//            Pose3D pose = tag.getTargetPoseCameraSpace();
//            double distanceIn = Math.hypot(pose.getPosition().x, pose.getPosition().z) * 39.37;
//
//            double aimError;
//            if (id == LEFT_SIDE_TAG) {
//                aimError = tx - LEFT_AIM_OFFSET_DEG;
//                telemetry.addLine("Aiming at LEFT side");
//            } else if (id == RIGHT_SIDE_TAG) {
//                aimError = tx - RIGHT_AIM_OFFSET_DEG;
//                telemetry.addLine("Aiming at RIGHT side");
//            } else {
//                continue;   // ignore any other tag
//            }
//
//            turnPower = Math.max(-0.4, Math.min(0.4, kP * aimError));
//            telemetry.addData("Tag", id);
//            telemetry.addData("Distance (in)", distanceIn);
//            break;   // aim at the first matching tag only
//        }
//    }
}

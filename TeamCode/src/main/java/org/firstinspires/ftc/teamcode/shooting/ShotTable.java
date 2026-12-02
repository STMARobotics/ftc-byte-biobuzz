package org.firstinspires.ftc.teamcode.shooting;

import com.qualcomm.robotcore.hardware.HardwareMap;

import java.util.TreeMap;

public class ShotTable {
    TreeMap<Double, ShotParams> table;
    boolean loadedOk = false;

    public static class ShotParams {
        public double rpm;
        public double hood;
    }

    // TODO: 11/30/26 implement me
    public ShotTable(String text){

    }

    // TODO: 11/30/26 implement me
    public static ShotTable fromAsset(HardwareMap hwMap){
        return new ShotTable("");
    }

    public boolean isLoadedOk(){
        return loadedOk;
    }

    // TODO: 11/30/26 implement me
    public double getMinRpms(){
        return 0;
    }

    // TODO: 11/30/26 implement me
    public ShotParams fetchShotParams(double ty){
        return this.table.get(ty);
    }
}

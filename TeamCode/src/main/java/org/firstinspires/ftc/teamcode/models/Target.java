package org.firstinspires.ftc.teamcode.models;

public class Target {
    private double distance;
    private double offset;

    public double getDistance() {
        return distance;
    }

    public void setDistance(double distance) {
        this.distance = distance;
    }

    public double getOffset() {
        return offset;
    }

    public void setOffset(double offset) {
        this.offset = offset;
    }

    public Target(double distance, double offset) {
        this.distance = distance;
        this.offset = offset;
    }
}

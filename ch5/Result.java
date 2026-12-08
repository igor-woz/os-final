package ch5;

/** Summary numbers of one scheduling run. */
public class Result {

    public final String name;
    public final double avgWait;
    public final double avgTurn;
    public final double avgResp;
    public final int switches;
    public final int endTime;

    public Result(String name, double avgWait, double avgTurn, double avgResp, int switches, int endTime) {
        this.name = name;
        this.avgWait = avgWait;
        this.avgTurn = avgTurn;
        this.avgResp = avgResp;
        this.switches = switches;
        this.endTime = endTime;
    }
}

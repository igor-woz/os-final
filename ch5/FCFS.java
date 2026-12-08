package ch5;

import common.Process;

import java.util.List;

/** First-Come, First-Served: FIFO queue, never preempts. */
public class FCFS extends Scheduler {

    public FCFS(List<Process> input) {
        super("FCFS", input);
    }

    @Override
    protected Process pickNext(int time) {
        return ready.remove(0);              // head of the FIFO queue
    }
}

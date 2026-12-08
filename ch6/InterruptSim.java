package ch6;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 6.2 Disabling interrupts as a critical-section solution, simulated step by step
 * (Java cannot really disable interrupts).
 * Each simulated thread runs:  DISABLE, CS, CS, CS, ENABLE, REM, REM, (repeat)
 * Each CPU has its OWN interrupt flag. A timer interrupt may switch the thread on a CPU
 * only while that CPU's interrupts are on.
 */
public class InterruptSim {

    enum Instr { DISABLE, CS, ENABLE, REM }

    private static final Instr[] PROGRAM = {
            Instr.DISABLE, Instr.CS, Instr.CS, Instr.CS, Instr.ENABLE, Instr.REM, Instr.REM};

    static class SimThread {
        final String name;
        int pc = 0;
        boolean onCPU = false;

        SimThread(String name) {
            this.name = name;
        }
    }

    static class SimCPU {
        final int id;
        SimThread current;
        boolean interruptsOn = true;

        SimCPU(int id) {
            this.id = id;
        }
    }

    private final List<SimCPU> cpus = new ArrayList<>();
    private final List<SimThread> threads = new ArrayList<>();
    private final Random rng;
    private int inCS = 0;
    private int violations = 0;

    public InterruptSim(int numCPUs, int numThreads, long seed) {
        if (numThreads < numCPUs) throw new IllegalArgumentException("Need at least as many threads as CPUs");
        rng = new Random(seed);
        for (int i = 0; i < numThreads; i++) threads.add(new SimThread("T" + i));
        for (int c = 0; c < numCPUs; c++) {
            SimCPU cpu = new SimCPU(c);
            cpu.current = threads.get(c);
            cpu.current.onCPU = true;
            cpus.add(cpu);
        }
    }

    private SimThread idleThread() {
        List<SimThread> free = new ArrayList<>();
        for (SimThread t : threads) if (!t.onCPU) free.add(t);
        return free.isEmpty() ? null : free.get(rng.nextInt(free.size()));
    }

    public void run(int steps, int showSteps) {
        for (int step = 1; step <= steps; step++) {
            StringBuilder line = new StringBuilder(String.format("step %-4d", step));
            for (SimCPU cpu : cpus) {
                SimThread t = cpu.current;
                Instr instr = PROGRAM[t.pc];
                switch (instr) {
                    case DISABLE:
                        cpu.interruptsOn = false;
                        inCS++;                         // the thread is entering its CS
                        break;
                    case ENABLE:
                        inCS--;
                        cpu.interruptsOn = true;
                        break;
                    default:
                        break;
                }
                line.append(String.format("| CPU%d: %s %-7s ints %-3s ", cpu.id, t.name, instr,
                        cpu.interruptsOn ? "on" : "OFF"));
                t.pc = (t.pc + 1) % PROGRAM.length;
                if (cpu.interruptsOn && rng.nextDouble() < 0.3) {     // timer interrupt
                    SimThread other = idleThread();
                    if (other != null) {
                        t.onCPU = false;
                        other.onCPU = true;
                        cpu.current = other;
                    }
                }
            }
            if (inCS > 1) {
                violations++;
                line.append("  <- VIOLATION: ").append(inCS).append(" threads in CS");
            }
            if (step <= showSteps) System.out.println(line);
        }
        System.out.println();
        System.out.println("CPUs = " + cpus.size() + ", threads = " + threads.size() + ", steps = " + steps
                + "  ->  mutual-exclusion violations: " + violations);
        if (cpus.size() == 1) {
            System.out.println("One CPU: while interrupts are off, nothing can switch the thread out, so it works.");
        } else {
            System.out.println("Several CPUs: disabling interrupts on one CPU does nothing to the others.");
        }
    }
}

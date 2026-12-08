package ch6;

import common.TraceLog;

/** Entry and exit sections of a critical-section solution, for thread number i. */
public interface CSLock {

    void enter(int i);

    void exit(int i);

    String name();

    /** Locks with interesting internal state log it here (flag[], turn, waiting[] ...). */
    default void setTrace(TraceLog trace) {
    }

    /** Makes any spinning enter() give up, so a timed test can always stop. */
    default void abort() {
    }

    /** Thrown out of a spin loop after abort(). */
    class Aborted extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public Aborted() {
            super("lock aborted", null, false, false);
        }
    }
}

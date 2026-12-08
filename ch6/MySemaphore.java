package ch6;

/**
 * Semaphore operations. Named P (wait) and V (signal), their original names:
 * a Java method cannot be called wait() because Object.wait() is final.
 */
public interface MySemaphore {

    void P();      // wait()

    void V();      // signal()

    int value();
}

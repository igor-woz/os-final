import ch5.Ch5Menu;
import ch6.Ch6Menu;
import ch7.Ch7Menu;
import ch8.Ch8Menu;
import ch9.Ch9Menu;
import common.Input;

/**
 * CUS1163 Operating Systems: every algorithm from Chapters 5-9, interactive.
 *
 * Compile (from this folder):   javac -d out Main.java common/*.java ch5/*.java ch6/*.java ch7/*.java ch8/*.java ch9/*.java
 * Run:                          java -cp out Main
 *
 * At every prompt the default is shown in [brackets]; press Enter to accept it.
 * Each demo first offers the slide example; answer n to type your own input.
 */
public class Main {

    public static void main(String[] args) {
        Input in = new Input(System.in);
        System.out.println("Operating Systems algorithms, Chapters 5-9");
        System.out.println("Tip: press Enter at any prompt to accept the [default].");
        while (true) {
            int c = in.menu("Main menu",
                    "Chapter 5: CPU Scheduling",
                    "Chapter 6: Synchronization Tools",
                    "Chapter 7: Classic Synchronization Problems",
                    "Chapter 8: Deadlocks",
                    "Chapter 9: Main Memory");
            switch (c) {
                case 1: new Ch5Menu(in).run(); break;
                case 2: new Ch6Menu(in).run(); break;
                case 3: new Ch7Menu(in).run(); break;
                case 4: new Ch8Menu(in).run(); break;
                case 5: new Ch9Menu(in).run(); break;
                default:
                    System.out.println("Bye. Good luck on the final!");
                    System.exit(0);       // also stops any daemon threads left by deadlock demos
            }
        }
    }
}

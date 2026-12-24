import java.util.Random;

/*
 * Evaluation experiment for the report (Evaluation / trade-offs).
 * It calls the real methods of BusReservation and compares the project's group rule
 * (best-fit block, fewest isolated seats) with a simple FIRST-FIT rule that was rejected.
 * Requests are random: single passengers (sizes 1) and groups (sizes 2 to 6).
 * Each trial starts with an empty bus and stops at the first request that cannot be served
 * because fewer seats are free than people asking.
 */

public class Experiment {
    static final int TRIALS = 2000;
    static final int[] SIZES = { 1, 1, 1, 1, 1, 1, 2, 2, 2, 2, 2, 3, 3, 3, 4, 4, 4, 5, 5, 6, 6 }; // six of the 21 entries are single passengers
    static final String[] PREFS = { "Window", "Aisle", "Front", "SameGender", "None" };

    // totals: [0]=sold seats at stop, [1]=groups together in one row, [2]=groups in two rows, [3]=groups scattered,
    // [4]=isolated free seats at stop, [5]=front-row seats sold at stop, [6]=singles with preference asked,
    // [7]=singles whose preference was met, [8]=number of groups, [9]=revenue
    static double[] run(boolean projectRule, long seed) {
        double[] t = new double[10];
        for (int trial = 0; trial < TRIALS; trial++) {
            BusReservation.resetBus();
            Random rnd = new Random(seed + trial);
            while (true) {
                int n = SIZES[rnd.nextInt(SIZES.length)];
                if (BusReservation.freeSeats() < n)
                    break;
                if (n == 1) {
                    char g = rnd.nextBoolean() ? 'M' : 'F';
                    String pref = PREFS[rnd.nextInt(PREFS.length)];
                    if (projectRule) {
                        int id = BusReservation.bookSeatAuto("S", g, pref);
                        int[] rc = BusReservation.findBooking(id);
                        if (!pref.equals("None")) {
                            t[6]++;
                            if (BusReservation.preferenceMet(rc[0], rc[1], pref)) t[7]++;
                        }
                    } else {
                        firstFitSingle(g);
                    }
                } else {
                    String[] names = new String[n];
                    char[] genders = new char[n];
                    for (int i = 0; i < n; i++) { names[i] = "G" + i; genders[i] = rnd.nextBoolean() ? 'M' : 'F'; }
                    t[8]++;
                    if (projectRule) {
                        BusReservation.bookGroup(names, genders);
                        String rule = BusReservation.lastRule;
                        if (rule.startsWith("ONE")) t[1]++;
                        else if (rule.startsWith("TWO")) t[2]++;
                        else t[3]++;
                    } else {
                        int kind = firstFitGroup(names, genders);
                        t[kind]++;
                    }
                }
            }
            t[0] += BusReservation.bookedSeats();
            t[4] += BusReservation.countIsolated();
            t[9] += BusReservation.ticketRevenue();
            for (int r = 0; r < 3; r++)
                for (int c = 0; c < BusReservation.COLS; c++)
                    if (BusReservation.seatMap[r][c] > 0) t[5]++;
        }
        return t;
    }

    static void firstFitSingle(char g) {
        for (int r = 0; r < BusReservation.ROWS; r++)
            for (int c = 0; c < BusReservation.COLS; c++)
                if (BusReservation.seatMap[r][c] == 0) {
                    BusReservation.placeSeat(r, c, BusReservation.nextId++, "S", g, "None");
                    return;
                }
    }

    // first-fit: first n free seats side by side in one row; else the first n free seats in seat order.
    // returns 1 = one row, 3 = scattered (two-row blocks are not tried by first-fit)
    static int firstFitGroup(String[] names, char[] genders) {
        int n = names.length, id = BusReservation.nextId++;
        for (int r = 0; r < BusReservation.ROWS; r++)
            for (int c = 0; c + n <= BusReservation.COLS; c++) {
                boolean ok = true;
                for (int k = 0; k < n; k++) if (BusReservation.seatMap[r][c + k] != 0) ok = false;
                if (ok) {
                    for (int k = 0; k < n; k++) BusReservation.placeSeat(r, c + k, id, names[k], genders[k], "Group of " + n);
                    return 1;
                }
            }
        int got = 0;
        for (int r = 0; r < BusReservation.ROWS && got < n; r++)
            for (int c = 0; c < BusReservation.COLS && got < n; c++)
                if (BusReservation.seatMap[r][c] == 0) {
                    BusReservation.placeSeat(r, c, id, names[got], genders[got], "Group of " + n);
                    got++;
                }
        return 3;
    }

    static void print(String title, double[] t) {
        double g = t[8];
        System.out.printf("%-34s sold %.2f | isolated %.2f | revenue Rs %.0f | groups in one row %.1f%%, two rows %.1f%%, scattered %.1f%%",
                title, t[0] / TRIALS, t[4] / TRIALS, t[9] / TRIALS, 100 * t[1] / g, 100 * t[2] / g, 100 * t[3] / g);
        if (t[6] > 0) System.out.printf(" | preference met %.1f%%", 100 * t[7] / t[6]);
        System.out.println();
    }

    public static void main(String[] args) {
        print("Project rule (best-fit, fewest gaps)", run(true, 12345));
        print("First-fit (rejected alternative)", run(false, 12345));
    }
}

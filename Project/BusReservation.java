import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Scanner;

/*
 * CSC103 Semester Project - Project 2: Intercity Coach Seat Reservation
 * Bus: 10 rows x 4 seats (A B | C D). A, D = window. B, C = aisle. Rows 1-3 = front.
 * Storage: seatMap[row][col] = booking ID (0 = free); names/genders/prefs hold the passenger of that seat.
 * Pricing: Rs 1500, +500 front rows, +200 window.   Cancellation: 80% refund, company keeps 20%.
 */

public class BusReservation {
    static final int ROWS = 10, COLS = 4;
    static final String FILE_NAME = "bookings.txt";
    static int[][] seatMap = new int[ROWS][COLS];
    static String[][] names = new String[ROWS][COLS];
    static char[][] genders = new char[ROWS][COLS];
    static String[][] prefs = new String[ROWS][COLS];
    static int nextId = 1, cancellationFees = 0, lastRefund = 0;
    static String lastRule = ""; // rule used by the last group booking
    static Scanner in = new Scanner(System.in);

    public static void main(String[] args) {
        int loaded = loadFromFile(FILE_NAME);
        System.out.println("===== INTERCITY COACH BOOKING SYSTEM =====");
        if (loaded >= 0) {
            System.out.printf("Loaded %d booked seats from %s\n", loaded, FILE_NAME);
        } else {
            System.out.println("No saved bookings found. Starting with an empty bus.");
        }
        int choice = -1;
        while (choice != 0) {
            choice = menu();
            if (choice == 1)
                displayMap();
            else if (choice == 2)
                bookBySeatNumber();
            else if (choice == 3)
                bookByPreference();
            else if (choice == 4)
                bookGroupMenu();
            else if (choice == 5)
                cancelMenu();
            else if (choice == 6)
                reports();
            else if (choice == 7)
                passengerList();
            else if (choice == 8) {
                if (saveToFile(FILE_NAME))
                    System.out.println("All bookings saved to " + FILE_NAME);
            } else if (choice == 9) {
                int count = loadFromFile(FILE_NAME);
                if (count >= 0)
                    System.out.printf("Reloaded %d booked seats from %s\n", count, FILE_NAME);
                else
                    System.out.println("Could not find " + FILE_NAME + ". Current bookings have been kept unchanged.");
            }
        }
        saveToFile(FILE_NAME);
        System.out.println("Bookings saved. Goodbye!");
    }

    // ================= MENU AND INPUT (with validation) =================

    public static int menu() {
        System.out.println("\n---------------- MENU ----------------");
        System.out.println("1. Show seat map");
        System.out.println("2. Book a single seat by seat number");
        System.out.println("3. Book a single seat by preference (auto)");
        System.out.println("4. Group booking (2 to 6 people)");
        System.out.println("5. Cancel a booking");
        System.out.println("6. Reports (occupancy and revenue)");
        System.out.println("7. Passenger list (sorted by seat)");
        System.out.println("8. Save bookings to file");
        System.out.println("9. Reload bookings from file");
        System.out.println("0. Exit");
        return readInt("Enter choice: ", 0, 9);
    }

    // reads one line; at the end of the input it saves and quits so the program
    // never hangs
    public static String readLine() {
        if (!in.hasNextLine()) {
            saveToFile(FILE_NAME);
            System.exit(0);
        }
        return in.nextLine();
    }

    public static int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            try {
                int value = Integer.parseInt(readLine().trim());
                if (value >= min && value <= max)
                    return value;
                System.out.printf("Please enter a number from %d to %d.\n", min, max);
            } catch (NumberFormatException e) {
                System.out.println("That is not a number. Try again.");
            }
        }
    }

    public static String readName(String prompt) {
        String text = "";
        while (text.length() == 0) {
            System.out.print(prompt);
            text = readLine().trim().replace(',', ' '); // a comma would break the save file
            if (text.length() == 0)
                System.out.println("Name cannot be empty.");
        }
        return text;
    }

    public static char readGender(String prompt) {
        while (true) {
            System.out.print(prompt);
            String text = readLine().trim().toUpperCase();
            if (text.equals("M") || text.equals("F"))
                return text.charAt(0);
            System.out.println("Please type M or F.");
        }
    }

    // ================= MENU ACTIONS =================

    public static void bookBySeatNumber() {
        System.out.print("Enter seat number (for example 3A): ");
        String seat = readLine().trim();
        String name = readName("Passenger name: ");
        char gender = readGender("Gender (M/F): ");
        int id = bookSeatByNumber(seat, name, gender, "Seat chosen");
        if (id == -1)
            System.out.println("Invalid seat number. Rows are 1-10 and seats are A-D.");
        else if (id == -2)
            System.out.println("Seat " + seat.toUpperCase() + " is already booked. Nothing was changed.");
        else {
            int[] rc = parseSeat(seat);
            System.out.printf("Booked! Booking ID %d, seat %s, price Rs %d\n", id, seatLabel(rc[0], rc[1]),
                    seatPrice(rc[0], rc[1]));
        }
    }

    public static void bookByPreference() {
        String name = readName("Passenger name: ");
        char gender = readGender("Gender (M/F): ");
        System.out.println("Preference: 1. Window  2. Aisle  3. Front  4. Same-gender neighbour  5. No preference");
        String[] choices = { "Window", "Aisle", "Front", "SameGender", "None" };
        String pref = choices[readInt("Enter preference: ", 1, 5) - 1];
        int id = bookSeatAuto(name, gender, pref);
        if (id == -2) {
            System.out.println("Sorry, the bus is completely full.");
            return;
        }
        int[] rc = findBooking(id);
        System.out.printf("Booked! Booking ID %d, seat %s, price Rs %d (preference: %s)\n", id, seatLabel(rc[0], rc[1]),
                seatPrice(rc[0], rc[1]), pref);
        if (!preferenceMet(rc[0], rc[1], pref)) {
            System.out.println("Note: your preference could not be met, so the best seat available was given.");
        }
    }

    public static void bookGroupMenu() {
        int n = readInt("How many people in the group (2-6)? ", 2, 6);
        String[] groupNames = new String[n];
        char[] groupGenders = new char[n];
        for (int i = 0; i < n; i++) {
            groupNames[i] = readName("Passenger " + (i + 1) + " name: ");
            groupGenders[i] = readGender("Passenger " + (i + 1) + " gender (M/F): ");
        }
        int id = bookGroup(groupNames, groupGenders);
        if (id == -2) {
            System.out.printf("Sorry, only %d seats are free, so a group of %d cannot be booked. Nothing was booked.\n",
                    freeSeats(), n);
            return;
        }
        System.out.printf("Group booked! Booking ID %d, rule used: %s\nSeats: ", id, lastRule);
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (seatMap[r][c] == id)
                    System.out.print(seatLabel(r, c) + " ");
            }
        }
        System.out.println();
    }

    public static void cancelMenu() {
        int id = readInt("Enter booking ID to cancel: ", 1, 9999);
        int freed = cancelBooking(id);
        if (freed == 0)
            System.out.println("No booking with ID " + id + " was found.");
        else
            System.out.printf("Booking %d cancelled. %d seat(s) are free again. Refund: Rs %d\n", id, freed,
                    lastRefund);
    }

    public static void reports() {
        System.out.println("\n========== REPORTS ==========");
        System.out.printf("Seats booked      : %d of %d\n", bookedSeats(), ROWS * COLS);
        System.out.printf("Seats free        : %d\n", freeSeats());
        System.out.printf("Occupancy         : %.1f%%\n", occupancyPercent());
        System.out.printf("Ticket revenue    : Rs %d\n", ticketRevenue());
        System.out.printf("Cancellation fees : Rs %d\n", cancellationFees);
        System.out.printf("TOTAL REVENUE     : Rs %d\n", ticketRevenue() + cancellationFees);
        System.out.printf("Isolated free seats (fragmentation): %d\n", countIsolated());
    }

    // seats are scanned row by row, so the list is already sorted by seat number
    public static void passengerList() {
        System.out.println("\n================ PASSENGER LIST (sorted by seat number) ================");
        System.out.printf("%-5s %-7s %-16s %-6s %-12s %s\n", "Seat", "Booking", "Name", "Gender", "Preference",
                "Price");
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (seatMap[r][c] != 0) {
                    System.out.printf("%-5s %-7d %-16s %-6c %-12s Rs %d\n", seatLabel(r, c), seatMap[r][c], names[r][c],
                            genders[r][c], prefs[r][c], seatPrice(r, c));
                }
            }
        }
        if (bookedSeats() == 0)
            System.out.println("(no passengers yet)");
    }

    // ================= SEAT MAP =================

    public static void resetBus() {
        seatMap = new int[ROWS][COLS];
        names = new String[ROWS][COLS];
        genders = new char[ROWS][COLS];
        prefs = new String[ROWS][COLS];
        nextId = 1;
        cancellationFees = 0;
    }

    public static void displayMap() {
        System.out.println("\n               INTERCITY COACH - SEAT MAP");
        System.out.println("              (front of the bus is at the top)");
        System.out.println("         Window  Aisle       Aisle  Window");
        System.out.println("Row  Zone   A      B        |    C      D      Price (A / B)");
        for (int r = 0; r < ROWS; r++) {
            System.out.printf("%2d %-6s ", r + 1, r < 3 ? " front" : "");
            for (int c = 0; c < COLS; c++) {
                if (c == 2)
                    System.out.print("  |  ");
                if (seatMap[r][c] == 0)
                    System.out.printf("[%-4s] ", seatLabel(r, c));
                else
                    System.out.printf("[#%02d%c%c] ", seatMap[r][c], genders[r][c], preferenceCode(prefs[r][c]));
            }
            System.out.printf("  Rs %d / %d\n", seatPrice(r, 0), seatPrice(r, 1));
        }
        System.out.println("Legend: [3A  ] = free seat; [#04FW] = booking ID 4, female, Window preference.");
        System.out.println("Preference codes: W=Window, A=Aisle, F=Front, G=Same-gender neighbour, N=None, S=Seat chosen, T=Group.");
        System.out.printf("Free seats: %d   Booked seats: %d\n", freeSeats(), bookedSeats());
    }

    // One-letter preference indicator shown directly on each booked seat.
    public static char preferenceCode(String pref) {
        if (pref == null) return '-';
        switch (pref.trim().toLowerCase()) {
            case "window": return 'W';
            case "aisle": return 'A';
            case "front": return 'F';
            case "samegender":
            case "same-gender neighbour": return 'G';
            case "none": return 'N';
            case "seat chosen": return 'S';
            case "group": return 'T';
            default:
                return pref.trim().toLowerCase().startsWith("group of ") ? 'T' : '?';
        }
    }

    public static String seatLabel(int r, int c) {
        return (r + 1) + "" + (char) ('A' + c);
    }

    // turns "3A" into {2, 0}; returns null if the text is not a real seat
    public static int[] parseSeat(String text) {
        if (text == null) return null;
        text = text.trim().toUpperCase();
        try {
            int row = Integer.parseInt(text.substring(0, text.length() - 1));
            int col = text.charAt(text.length() - 1) - 'A';
            if (row >= 1 && row <= ROWS && col >= 0 && col < COLS)
                return new int[] { row - 1, col };
        } catch (RuntimeException e) // empty text or letters instead of a number
        {
        }
        return null;
    }

    public static int seatPrice(int r, int c) {
        return 1500 + (r < 3 ? 500 : 0) + (c == 0 || c == COLS - 1 ? 200 : 0);
    }

    public static int bookedSeats() {
        int count = 0;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (seatMap[r][c] > 0)
                    count++;
            }
        }
        return count;
    }

    public static int freeSeats() {
        return ROWS * COLS - bookedSeats();
    }

    // first cell of a booking, or null if the ID is not on the bus
    public static int[] findBooking(int id) {
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (seatMap[r][c] == id)
                    return new int[] { r, c };
            }
        }
        return null;
    }

    // the ONLY method that writes a passenger into the map, so a seat can never be
    // double-booked
    public static boolean placeSeat(int r, int c, int id, String name, char gender, String pref) {
        if (r < 0 || r >= ROWS || c < 0 || c >= COLS || id <= 0
                || name == null || name.trim().isEmpty()
                || (gender != 'M' && gender != 'F') || pref == null || pref.trim().isEmpty())
            return false;
        if (seatMap[r][c] != 0)
            return false;
        seatMap[r][c] = id;
        names[r][c] = name;
        genders[r][c] = gender;
        prefs[r][c] = pref;
        return true;
    }

    // isolated seat = free seat whose left and right neighbours (same row) are not
    // free.
    // Nobody can sit beside a friend there and no group can use it.
    public static int countIsolated() {
        int count = 0;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                boolean left = c > 0 && seatMap[r][c - 1] == 0;
                boolean right = c < COLS - 1 && seatMap[r][c + 1] == 0;
                if (seatMap[r][c] == 0 && !left && !right)
                    count++;
            }
        }
        return count;
    }

    // ================= SINGLE BOOKINGS =================

    // returns the booking ID, or -1 = invalid seat text, -2 = seat already booked
    public static int bookSeatByNumber(String seat, String name, char gender, String pref) {
        int[] rc = parseSeat(seat);
        if (rc == null)
            return -1;
        if (!placeSeat(rc[0], rc[1], nextId, name, gender, pref))
            return -2;
        return nextId++;
    }

    // returns the booking ID, or -2 if the bus is full
    public static int bookSeatAuto(String name, char gender, String pref) {
        if (name == null || name.trim().isEmpty() || (gender != 'M' && gender != 'F')
                || pref == null || pref.trim().isEmpty())
            return -2;
        int[] rc = autoAllocate(pref, gender);
        if (rc == null)
            return -2;
        placeSeat(rc[0], rc[1], nextId, name, gender, pref);
        return nextId++;
    }

    /*
     * Every free seat gets a score, the best score wins (ties: front-most seat).
     * +100 seat matches the preference (window / aisle / front)
     * same-gender: +100 pair-mate same gender, +50 pair-mate empty, -100 pair-mate
     * other gender
     * -10 for every isolated single seat the choice would leave behind (limits
     * fragmentation)
     * A preference beats fragmentation; if no seat matches, the best remaining seat
     * is given.
     */
    public static int[] autoAllocate(String pref, char gender) {
        if (pref == null || (gender != 'M' && gender != 'F')) return null;
        int[] best = null;
        int bestScore = -100000;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (seatMap[r][c] != 0)
                    continue;
                int score = 0;
                if (pref.equals("SameGender")) {
                    int mate = seatMap[r][c ^ 1]; // pair-mate: A<->B and C<->D
                    score = mate == 0 ? 50 : (genders[r][c ^ 1] == gender ? 100 : -100);
                } else if (preferenceMet(r, c, pref) && !pref.equals("None")) {
                    score = 100;
                }
                score = score - 10 * fragAfter(new int[] { r * COLS + c });
                if (score > bestScore) {
                    bestScore = score;
                    best = new int[] { r, c };
                }
            }
        }
        return best;
    }

    public static boolean preferenceMet(int r, int c, String pref) {
        if (pref.equals("Window"))
            return c == 0 || c == COLS - 1;
        if (pref.equals("Aisle"))
            return c == 1 || c == 2;
        if (pref.equals("Front"))
            return r < 3;
        if (pref.equals("SameGender")) {
            // An empty neighbouring seat cannot guarantee a same-gender neighbour.
            // The preference is met only when the paired seat is already occupied
            // by a passenger of the same gender.
            int mate = c ^ 1; // A<->B and C<->D
            return seatMap[r][mate] > 0 && genders[r][mate] == genders[r][c];
        }
        return true;
    }

    // ================= GROUP BOOKING (2 to 6 people) =================

    // returns the booking ID, or -1 = size not 2..6, -2 = not enough free seats
    // (nothing is booked)
    public static int bookGroup(String[] groupNames, char[] groupGenders) {
        if (groupNames == null || groupGenders == null || groupNames.length != groupGenders.length)
            return -1;
        int n = groupNames.length;
        if (n < 2 || n > 6)
            return -1;
        for (int i = 0; i < n; i++) {
            if (groupNames[i] == null || groupNames[i].trim().isEmpty()
                    || (groupGenders[i] != 'M' && groupGenders[i] != 'F'))
                return -1;
        }
        int[] seats = findGroupSeats(n);
        if (seats == null)
            return -2;
        for (int i = 0; i < n; i++) {
            placeSeat(seats[i] / COLS, seats[i] % COLS, nextId, groupNames[i], groupGenders[i], "Group of " + n);
        }
        return nextId++;
    }

    /*
     * GROUP RULE (seats are numbers 0..39 = row * 4 + col). The first level that
     * works is used:
     * Level 1 ONE ROW : n side-by-side seats in one row (n up to 4)
     * Level 2 TWO ROWS : a seats in row r and n - a seats in row r + 1
     * Level 3 SCATTERED : longest free runs anywhere until everyone has a seat
     * Level 4 REJECT : fewer than n free seats -> nothing is booked
     * Inside a level the choice leaving the fewest isolated seats wins; ties go to
     * the front-most row.
     */
    public static int[] findGroupSeats(int n) {
        if (n < 2 || n > 6 || freeSeats() < n)
            return null; // level 4
        String[] rules = { "ONE ROW (seated side by side)", "TWO NEIGHBOURING ROWS (split group)" };
        for (int level = 0; level < 2; level++) {
            int[] best = null;
            int bestFrag = 100000;
            for (int r = 0; r < ROWS - level; r++) {
                for (int a = (level == 0 ? n : 1); a <= (level == 0 ? n : n - 1); a++) {
                    int b = n - a;
                    if (a > COLS || b > COLS)
                        continue;
                    for (int c1 = 0; c1 + a <= COLS; c1++) {
                        for (int c2 = 0; c2 + b <= COLS && (level == 1 || c2 == 0); c2++) {
                            int[] seats = join(window(r, c1, a), window(r + 1, c2, b));
                            int frag = allFree(seats) ? fragAfter(seats) : 100000;
                            if (frag < 100000 && (best == null || frag < bestFrag)) {
                                best = seats;
                                bestFrag = frag;
                            }
                        }
                    }
                }
            }
            if (best != null) {
                lastRule = rules[level];
                return best;
            }
        }
        // level 3: take the longest free run again and again
        int[] result = new int[n];
        int got = 0;
        while (got < n) {
            int bestR = 0, bestC = 0, bestLen = 0;
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    int len = 0;
                    while (c + len < COLS && seatMap[r][c + len] == 0)
                        len++;
                    if (len > bestLen) {
                        bestLen = len;
                        bestR = r;
                        bestC = c;
                    }
                }
            }
            int take = Math.min(bestLen, n - got);
            for (int k = 0; k < take; k++) {
                result[got++] = bestR * COLS + bestC + k;
                seatMap[bestR][bestC + k] = -1; // reserve temporarily
            }
        }
        for (int i = 0; i < n; i++)
            seatMap[result[i] / COLS][result[i] % COLS] = 0;
        lastRule = "SCATTERED (no block was large enough)";
        return result;
    }

    // seat numbers of len seats side by side from (r, c); len 0 gives an empty
    // array
    public static int[] window(int r, int c, int len) {
        int[] seats = new int[len];
        for (int i = 0; i < len; i++)
            seats[i] = r * COLS + c + i;
        return seats;
    }

    public static int[] join(int[] x, int[] y) {
        int[] all = new int[x.length + y.length];
        System.arraycopy(x, 0, all, 0, x.length);
        System.arraycopy(y, 0, all, x.length, y.length);
        return all;
    }

    public static boolean allFree(int[] seats) {
        for (int s : seats) {
            if (seatMap[s / COLS][s % COLS] != 0)
                return false;
        }
        return true;
    }

    // how many isolated free seats would exist if these seats were taken?
    public static int fragAfter(int[] seats) {
        for (int s : seats)
            seatMap[s / COLS][s % COLS] = -1;
        int count = countIsolated();
        for (int s : seats)
            seatMap[s / COLS][s % COLS] = 0;
        return count;
    }

    // ================= CANCELLATION AND REPORT NUMBERS =================

    // frees exactly the seats of this booking; returns how many (0 = ID not found)
    public static int cancelBooking(int id) {
        if (id <= 0) return 0;
        int freed = 0;
        lastRefund = 0;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (seatMap[r][c] == id) {
                    int fee = seatPrice(r, c) * 20 / 100;
                    cancellationFees += fee;
                    lastRefund += seatPrice(r, c) - fee;
                    seatMap[r][c] = 0;
                    names[r][c] = null;
                    genders[r][c] = 0;
                    prefs[r][c] = null;
                    freed++;
                }
            }
        }
        return freed;
    }

    public static double occupancyPercent() {
        return bookedSeats() * 100.0 / (ROWS * COLS);
    }

    public static int ticketRevenue() {
        int total = 0;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (seatMap[r][c] != 0)
                    total += seatPrice(r, c);
            }
        }
        return total;
    }

    // ================= FILE: SAVE AND RELOAD =================
    // NEXTID,5 | FEES,400 | SEAT,bookingId,row,col,name,gender,preference

    public static boolean saveToFile(String fileName) {
        File target = new File(fileName);
        File temp = new File(fileName + ".tmp");
        try (PrintWriter out = new PrintWriter(new FileWriter(temp))) {
            out.println("NEXTID," + nextId);
            out.println("FEES," + cancellationFees);
            for (int r = 0; r < ROWS; r++) {
                for (int c = 0; c < COLS; c++) {
                    if (seatMap[r][c] > 0) {
                        String safeName = names[r][c] == null ? "" :
                                names[r][c].replace(',', ' ').replace('\n', ' ').replace('\r', ' ');
                        String safePref = prefs[r][c] == null ? "None" :
                                prefs[r][c].replace(',', ' ').replace('\n', ' ').replace('\r', ' ');
                        out.println("SEAT," + seatMap[r][c] + "," + r + "," + c + ","
                                + safeName + "," + genders[r][c] + "," + safePref);
                    }
                }
            }
            if (out.checkError()) throw new IOException("Error writing temporary save file.");
        } catch (IOException e) {
            System.out.println("Could not save the file: " + e.getMessage());
            temp.delete();
            return false;
        }

        try {
            try {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicMoveNotSupported) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            System.out.println("Could not finalize the save file: " + e.getMessage());
            try { 
                Files.deleteIfExists(temp.toPath()); 
            } catch (IOException ignored) { }
            return false;
        }
    }

    // rebuilds the bus from the file; returns seats loaded, or -1 if the file is
    // missing.
    // A bad or double-booked line is skipped with a warning, so the loaded map is
    // always valid.
    public static int loadFromFile(String fileName) {
        // Load into temporary arrays first. The live bus is replaced only after the
        // entire file has been read, so an I/O error cannot destroy current bookings.
        int[][] newSeatMap = new int[ROWS][COLS];
        String[][] newNames = new String[ROWS][COLS];
        char[][] newGenders = new char[ROWS][COLS];
        String[][] newPrefs = new String[ROWS][COLS];
        int loaded = 0;
        int maxId = 0;
        int savedNext = 1;
        int savedFees = 0;
        int lineNo = 0;

        try (Scanner reader = new Scanner(new File(fileName))) {
            while (reader.hasNextLine()) {
                String line = reader.nextLine().trim();
                lineNo++;
                if (line.isEmpty()) continue;

                String[] parts = line.split(",", -1);
                try {
                    if (parts.length == 2 && "NEXTID".equals(parts[0])) {
                        int value = Integer.parseInt(parts[1]);
                        if (value < 1) throw new IllegalArgumentException();
                        savedNext = value;
                    } else if (parts.length == 2 && "FEES".equals(parts[0])) {
                        int value = Integer.parseInt(parts[1]);
                        if (value < 0) throw new IllegalArgumentException();
                        savedFees = value;
                    } else if (parts.length == 7 && "SEAT".equals(parts[0])) {
                        int id = Integer.parseInt(parts[1]);
                        int row = Integer.parseInt(parts[2]);
                        int col = Integer.parseInt(parts[3]);
                        String passengerName = parts[4].trim();
                        char gender = parts[5].trim().isEmpty() ? '?' : parts[5].trim().charAt(0);
                        String preference = parts[6].trim();

                        boolean valid = id > 0 && row >= 0 && row < ROWS
                                && col >= 0 && col < COLS
                                && !passengerName.isEmpty()
                                && (gender == 'M' || gender == 'F')
                                && !preference.isEmpty()
                                && newSeatMap[row][col] == 0;
                        if (!valid) {
                            System.out.println("Warning: line " + lineNo
                                    + " skipped (invalid data or duplicate seat).");
                            continue;
                        }
                        newSeatMap[row][col] = id;
                        newNames[row][col] = passengerName;
                        newGenders[row][col] = gender;
                        newPrefs[row][col] = preference;
                        loaded++;
                        maxId = Math.max(maxId, id);
                    } else {
                        System.out.println("Warning: line " + lineNo
                                + " skipped (unrecognized or incomplete record).");
                    }
                } catch (RuntimeException e) {
                    System.out.println("Warning: line " + lineNo
                            + " skipped (invalid number or record).");
                }
            }
            if (reader.ioException() != null) throw reader.ioException();
        } catch (FileNotFoundException e) {
            return -1;
        } catch (IOException e) {
            System.out.println("Could not read saved bookings: " + e.getMessage());
            return -1;
        } catch (RuntimeException e) {
            System.out.println("Could not read saved bookings: " + e.getMessage());
            return -1;
        }

        // Commit only after a successful read.
        seatMap = newSeatMap;
        names = newNames;
        genders = newGenders;
        prefs = newPrefs;
        cancellationFees = savedFees;
        nextId = Math.max(savedNext, maxId + 1);
        lastRefund = 0;
        lastRule = "";
        return loaded;
    }

}

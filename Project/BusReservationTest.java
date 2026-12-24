import static org.junit.Assert.*;


import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;

import org.junit.Before;
import org.junit.Test;

/*
 * JUnit 4 tests for the allocation, cancellation, report and file logic of BusReservation.
 * Every test starts from an empty bus (resetBus), so the tests do not depend on each other.
 * Seat numbers in the comments use the bus labels, for example 1A = row 0, column 0.
 */

public class BusReservationTest {
    private static final String TEST_FILE = "test_bookings.txt";

    @Before
    public void emptyBus() {
        BusReservation.resetBus();
        BusReservation.lastRefund = 0;
        BusReservation.lastRule = "";
        new File(TEST_FILE).delete();
    }

    // ---------- helpers ----------

    // books every seat except the listed ones (labels such as "7A"), one booking ID per seat
    private static void fillExcept(String... freeLabels) {
        int id = 1;
        for (int r = 0; r < BusReservation.ROWS; r++) {
            for (int c = 0; c < BusReservation.COLS; c++) {
                boolean keepFree = false;
                for (String label : freeLabels) {
                    if (BusReservation.seatLabel(r, c).equals(label))
                        keepFree = true;
                }
                if (!keepFree) {
                    char g = (id % 2 == 0) ? 'M' : 'F';
                    assertTrue(BusReservation.placeSeat(r, c, id, "P" + id, g, "None"));
                    id++;
                }
            }
        }
        BusReservation.nextId = id;
    }

    private static int countCells(int id) {
        int n = 0;
        for (int r = 0; r < BusReservation.ROWS; r++)
            for (int c = 0; c < BusReservation.COLS; c++)
                if (BusReservation.seatMap[r][c] == id)
                    n++;
        return n;
    }

    private static String seatsOf(int id) {
        String s = "";
        for (int r = 0; r < BusReservation.ROWS; r++)
            for (int c = 0; c < BusReservation.COLS; c++)
                if (BusReservation.seatMap[r][c] == id)
                    s += BusReservation.seatLabel(r, c) + " ";
        return s.trim();
    }

    // ---------- single seat booking ----------

    @Test
    public void test01_emptyBusHasNoBookings() {
        assertEquals(0, BusReservation.bookedSeats());
        assertEquals(40, BusReservation.freeSeats());
        assertEquals(0.0, BusReservation.occupancyPercent(), 0.001);
    }

    @Test
    public void test02_bookSingleSeatByNumberStoresPassenger() {
        int id = BusReservation.bookSeatByNumber("1A", "Ali", 'M', "Seat chosen");
        assertEquals(1, id);
        assertEquals(1, BusReservation.seatMap[0][0]);
        assertEquals("Ali", BusReservation.names[0][0]);
        assertEquals('M', BusReservation.genders[0][0]);
        assertEquals(1, BusReservation.bookedSeats());
    }

    @Test
    public void test03_seatCanNeverBeDoubleBooked() {
        BusReservation.bookSeatByNumber("1A", "Ali", 'M', "Seat chosen");
        int second = BusReservation.bookSeatByNumber("1a", "Bilal", 'M', "Seat chosen");
        assertEquals(-2, second);
        assertEquals("Ali", BusReservation.names[0][0]);
        assertEquals(1, BusReservation.bookedSeats());
        assertEquals(2, BusReservation.nextId); // the failed request did not use up an ID
    }

    @Test
    public void test04_invalidSeatTextIsRejected() {
        String[] bad = { "11A", "0A", "3E", "A", "", "AA", "-1B", null };
        for (String seat : bad)
            assertEquals("seat " + seat, -1, BusReservation.bookSeatByNumber(seat, "Ali", 'M', "Seat chosen"));
        assertEquals(0, BusReservation.bookedSeats());
    }

    @Test
    public void test05_pricingScheme() {
        assertEquals(2200, BusReservation.seatPrice(0, 0)); // front + window
        assertEquals(2000, BusReservation.seatPrice(2, 1)); // front + aisle
        assertEquals(1700, BusReservation.seatPrice(3, 3)); // normal + window
        assertEquals(1500, BusReservation.seatPrice(9, 2)); // normal + aisle
    }

    // ---------- automatic allocation by preference ----------

    @Test
    public void test06_windowPreferenceGivesWindowSeat() {
        int id = BusReservation.bookSeatAuto("Ayesha", 'F', "Window");
        int[] rc = BusReservation.findBooking(id);
        assertTrue(rc[1] == 0 || rc[1] == 3);
        assertTrue(BusReservation.preferenceMet(rc[0], rc[1], "Window"));
    }

    @Test
    public void test07_sameGenderPreferenceChoosesSameGenderNeighbour() {
        BusReservation.bookSeatByNumber("2A", "Hira", 'F', "Seat chosen");
        int id = BusReservation.bookSeatAuto("Zara", 'F', "SameGender");
        assertEquals("2B", seatsOf(id));
    }

    @Test
    public void test08_sameGenderPreferenceAvoidsOppositeGenderNeighbour() {
        BusReservation.bookSeatByNumber("2A", "Omar", 'M', "Seat chosen");
        int id = BusReservation.bookSeatAuto("Zara", 'F', "SameGender");
        assertNotEquals("2B", seatsOf(id));
    }

    @Test
    public void test09_fullBusRejectsAutoBooking() {
        fillExcept();
        assertEquals(-2, BusReservation.bookSeatAuto("Ali", 'M', "Window"));
        assertEquals(40, BusReservation.bookedSeats());
    }

    // ---------- group booking ----------

    private static int group(int n) {
        String[] names = new String[n];
        char[] genders = new char[n];
        for (int i = 0; i < n; i++) {
            names[i] = "G" + (i + 1);
            genders[i] = (i % 2 == 0) ? 'M' : 'F';
        }
        return BusReservation.bookGroup(names, genders);
    }

    @Test
    public void test10_groupOfFourOnEmptyBusSitsInOneRow() {
        int id = group(4);
        assertEquals(4, countCells(id));
        assertTrue(BusReservation.lastRule.startsWith("ONE ROW"));
        int row = BusReservation.findBooking(id)[0];
        for (int c = 0; c < BusReservation.COLS; c++)
            assertEquals(id, BusReservation.seatMap[row][c]);
        assertEquals(0, BusReservation.countIsolated());
    }

    @Test
    public void test11_groupOfFiveUsesTwoNeighbouringRows() {
        int id = group(5);
        assertEquals(5, countCells(id));
        assertTrue(BusReservation.lastRule.startsWith("TWO NEIGHBOURING ROWS"));
        int firstRow = BusReservation.findBooking(id)[0];
        int rowsUsed = 0;
        for (int r = 0; r < BusReservation.ROWS; r++) {
            boolean used = false;
            for (int c = 0; c < BusReservation.COLS; c++)
                if (BusReservation.seatMap[r][c] == id)
                    used = true;
            if (used) {
                rowsUsed++;
                assertTrue(r == firstRow || r == firstRow + 1);
            }
        }
        assertEquals(2, rowsUsed);
    }

    @Test
    public void test12_groupOfFourOnAlmostFullBusTakesTheOnlyFreeRow() {
        fillExcept("8A", "8B", "8C", "8D");
        int id = group(4);
        assertTrue(id > 0);
        assertEquals("8A 8B 8C 8D", seatsOf(id));
        assertEquals(40, BusReservation.bookedSeats());
    }

    @Test
    public void test13_groupLargerThanFreeSeatsFailsAndBooksNothing() {
        fillExcept("10B", "10C", "10D");
        int idBefore = BusReservation.nextId;
        assertEquals(-2, group(4));
        assertEquals(37, BusReservation.bookedSeats());
        assertEquals(3, BusReservation.freeSeats());
        assertEquals(idBefore, BusReservation.nextId);
    }

    @Test
    public void test14_groupFallsBackToScatteredSeatsWhenNoBlockExists() {
        // free seats are 1A 1C 2A 2C 3A 3C 4A 4C: every one is a single seat
        fillExcept("1A", "1C", "2A", "2C", "3A", "3C", "4A", "4C");
        int id = group(6);
        assertTrue(id > 0);
        assertTrue(BusReservation.lastRule.startsWith("SCATTERED"));
        assertEquals(6, countCells(id));
        assertEquals("1A 1C 2A 2C 3A 3C", seatsOf(id));
        assertEquals(2, BusReservation.freeSeats());
    }

    @Test
    public void test15_groupSizeOutsideTwoToSixIsRejected() {
        assertEquals(-1, BusReservation.bookGroup(new String[] { "Solo" }, new char[] { 'M' }));
        String[] seven = { "a", "b", "c", "d", "e", "f", "g" };
        assertEquals(-1, BusReservation.bookGroup(seven, new char[] { 'M', 'M', 'M', 'M', 'M', 'M', 'M' }));
        assertEquals(0, BusReservation.bookedSeats());
    }

    // ---------- cancellation ----------

    @Test
    public void test16_cancelFreesExactlyTheSeatsOfThatBooking() {
        int single = BusReservation.bookSeatByNumber("1A", "Ali", 'M', "Seat chosen");
        int grp = group(4);
        int freed = BusReservation.cancelBooking(grp);
        assertEquals(4, freed);
        assertEquals(0, countCells(grp));
        assertEquals(1, countCells(single));
        assertEquals("Ali", BusReservation.names[0][0]);
        assertEquals(1, BusReservation.bookedSeats());
    }

    @Test
    public void test17_cancelThenRebookReusesTheFreedSeats() {
        int first = group(5);
        String seats = seatsOf(first);
        assertEquals(5, BusReservation.cancelBooking(first));
        int second = group(5);
        assertTrue(second > first); // booking IDs are never reused
        assertEquals(seats, seatsOf(second));
    }

    @Test
    public void test18_cancelUnknownOrInvalidIdChangesNothing() {
        BusReservation.bookSeatByNumber("1A", "Ali", 'M', "Seat chosen");
        assertEquals(0, BusReservation.cancelBooking(99));
        assertEquals(0, BusReservation.cancelBooking(0));
        assertEquals(0, BusReservation.cancelBooking(-3));
        assertEquals(1, BusReservation.bookedSeats());
    }

    // ---------- reports ----------

    @Test
    public void test19_occupancyRevenueAndCancellationFee() {
        int a = BusReservation.bookSeatByNumber("1A", "Ali", 'M', "Seat chosen"); // Rs 2200
        BusReservation.bookSeatByNumber("10D", "Sara", 'F', "Seat chosen"); // Rs 1700
        assertEquals(5.0, BusReservation.occupancyPercent(), 0.001);
        assertEquals(3900, BusReservation.ticketRevenue());
        BusReservation.cancelBooking(a); // company keeps 20% of 2200 = 440
        assertEquals(440, BusReservation.cancellationFees);
        assertEquals(1760, BusReservation.lastRefund);
        assertEquals(1700, BusReservation.ticketRevenue());
        assertEquals(2.5, BusReservation.occupancyPercent(), 0.001);
    }

    // ---------- file save and reload ----------

    @Test
    public void test20_saveAndReloadRebuildsTheSameSeatMap() {
        BusReservation.bookSeatByNumber("1A", "Ali", 'M', "Seat chosen");
        BusReservation.bookSeatAuto("Ayesha", 'F', "Window");
        group(5);
        int toCancel = BusReservation.bookSeatByNumber("7B", "Temp", 'M', "Seat chosen");
        BusReservation.cancelBooking(toCancel);
        assertTrue(BusReservation.saveToFile(TEST_FILE));

        int[][] map = new int[BusReservation.ROWS][BusReservation.COLS];
        String[][] nm = new String[BusReservation.ROWS][BusReservation.COLS];
        char[][] gd = new char[BusReservation.ROWS][BusReservation.COLS];
        String[][] pf = new String[BusReservation.ROWS][BusReservation.COLS];
        for (int r = 0; r < BusReservation.ROWS; r++) {
            for (int c = 0; c < BusReservation.COLS; c++) {
                map[r][c] = BusReservation.seatMap[r][c];
                nm[r][c] = BusReservation.names[r][c];
                gd[r][c] = BusReservation.genders[r][c];
                pf[r][c] = BusReservation.prefs[r][c];
            }
        }
        int nextId = BusReservation.nextId, fees = BusReservation.cancellationFees;

        BusReservation.resetBus();
        assertEquals(0, BusReservation.bookedSeats());
        assertEquals(7, BusReservation.loadFromFile(TEST_FILE));

        for (int r = 0; r < BusReservation.ROWS; r++) {
            for (int c = 0; c < BusReservation.COLS; c++) {
                assertEquals(map[r][c], BusReservation.seatMap[r][c]);
                assertEquals(nm[r][c], BusReservation.names[r][c]);
                assertEquals(gd[r][c], BusReservation.genders[r][c]);
                assertEquals(pf[r][c], BusReservation.prefs[r][c]);
            }
        }
        assertEquals(nextId, BusReservation.nextId);
        assertEquals(fees, BusReservation.cancellationFees);
        new File(TEST_FILE).delete();
    }

    @Test
    public void test21_noDoubleBookingAfterReload() {
        BusReservation.bookSeatByNumber("5C", "Ali", 'M', "Seat chosen");
        BusReservation.saveToFile(TEST_FILE);
        BusReservation.resetBus();
        BusReservation.loadFromFile(TEST_FILE);
        assertEquals(-2, BusReservation.bookSeatByNumber("5C", "Bilal", 'M', "Seat chosen"));
        int id = BusReservation.bookSeatByNumber("5D", "Bilal", 'M', "Seat chosen");
        assertEquals(2, id); // IDs continue after the reload
        new File(TEST_FILE).delete();
    }

    @Test
    public void test22_reloadSkipsDuplicateSeatsAndDamagedLines() throws IOException {
        try (PrintWriter out = new PrintWriter(new FileWriter(TEST_FILE))) {
            out.println("NEXTID,4");
            out.println("FEES,0");
            out.println("SEAT,1,0,0,Ali,M,Seat chosen");
            out.println("SEAT,2,0,1,Sara,F,Window");
            out.println("SEAT,3,0,0,Intruder,M,None"); // same seat as booking 1
            out.println("SEAT,x,1,1,Broken,F,None"); // not a number
            out.println("SEAT,5,12,0,Far,M,None"); // row outside the bus
        }
        assertEquals(2, BusReservation.loadFromFile(TEST_FILE));
        assertEquals("Ali", BusReservation.names[0][0]);
        assertEquals(1, BusReservation.seatMap[0][0]);
        assertEquals(2, BusReservation.bookedSeats());
        new File(TEST_FILE).delete();
    }

    @Test
    public void test23_missingFileKeepsCurrentBookings() {
        BusReservation.bookSeatByNumber("1A", "Ali", 'M', "Seat chosen");
        assertEquals(-1, BusReservation.loadFromFile("no_such_file.txt"));
        assertEquals(1, BusReservation.bookedSeats());
        assertEquals("Ali", BusReservation.names[0][0]);
    }

    // ---------- fragmentation ----------

    @Test
    public void test24_isolatedSeatsAreCounted() {
        BusReservation.bookSeatByNumber("1B", "Ali", 'M', "Seat chosen");
        BusReservation.bookSeatByNumber("1D", "Sara", 'F', "Seat chosen");
        // 1A is alone (1B booked) and 1C is alone (1B and 1D booked)
        assertEquals(2, BusReservation.countIsolated());
    }
    
    public static void main(String[] args) {
        org.junit.runner.Result result = org.junit.runner.JUnitCore.runClasses(BusReservationTest.class);
        for (org.junit.runner.notification.Failure failure : result.getFailures()) {
            System.out.println("FAILED: " + failure.toString());
        }
        System.out.println("Passed: " + (result.getRunCount() - result.getFailureCount())
                + "/" + result.getRunCount());
    }

}

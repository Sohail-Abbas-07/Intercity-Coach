# Intercity Coach: Seat Reservation and Allocation

A console booking program for one coach with 10 rows of 4 seats (A B | C D).

## Files

| File | Purpose |
| --- | --- |
| `BusReservation.java` | The whole program (menu, seat map, allocation, cancellation, reports, file save and reload) |
| `BusReservationTest.java` | 24 JUnit 4 tests for allocation, cancellation, reports and file logic |
| `Experiment.java` | Small experiment comparing the program's allocation with simple first-fit |
| `bookings.txt` | Created by the program. It holds all bookings and is loaded again at the next start |

## Requirements

* JDK 11 or newer (`javac` and `java` on the PATH).
* For the tests only, download these into the project folder:
  * [junit-4.13.2.jar](https://repo1.maven.org/maven2/junit/junit/4.13.2/junit-4.13.2.jar)
  * [hamcrest-core-1.3.jar](https://repo1.maven.org/maven2/org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar)

## Get the code

```
git clone https://github.com/Sohail-Abbas-07/Intercity-Coach.git
cd Intercity-Coach
```

## Compile and run the program

Windows, Linux or macOS, inside the project folder:

```
javac BusReservation.java
java BusReservation
```

In VS Code you can also press Run on `BusReservation.java` (Code Runner or the Java extension).
Run the program from the project folder so `bookings.txt` is found and saved there.

## Compile and run the JUnit tests

Windows:

```
javac -cp ".;junit-4.13.2.jar;hamcrest-core-1.3.jar" BusReservation.java BusReservationTest.java
java -cp ".;junit-4.13.2.jar;hamcrest-core-1.3.jar" org.junit.runner.JUnitCore BusReservationTest
```

Linux or macOS: use `:` instead of `;` in the class path.
Expected result: `OK (24 tests)`. The warnings about skipped lines are expected, because one test loads a damaged file on purpose.

## Run the experiment

```
javac BusReservation.java Experiment.java
java Experiment
```

## Using the program

Type the number of a menu item and press Enter.

| Menu | Action |
| --- | --- |
| 1 | Show the seat map |
| 2 | Book one seat by seat number, for example `3A` or `10d` |
| 3 | Book one seat automatically: Window, Aisle, Front, Same-gender neighbour or No preference |
| 4 | Group booking of 2 to 6 people (one booking ID for the whole group) |
| 5 | Cancel a booking by its booking ID (the whole booking is freed) |
| 6 | Reports: occupancy, ticket revenue, cancellation fees, total revenue, isolated free seats |
| 7 | Passenger list sorted by seat number |
| 8 | Save all bookings to `bookings.txt` |
| 9 | Reload all bookings from `bookings.txt` |
| 0 | Exit (bookings are saved automatically) |

Seat map symbols: `[3A  ]` is a free seat. `[#04FW]` is booking ID 4, female, Window preference.
Preference codes: W = Window, A = Aisle, F = Front, G = Same-gender neighbour, N = None,
S = Seat chosen by number, T = Group.

## Rules in one sentence each

* Price: every seat costs Rs 1500, plus Rs 500 in rows 1 to 3, plus Rs 200 for a window seat.
* Cancellation: the passenger gets back 80 percent of the seat price and the company keeps 20 percent.
* Groups: one row if possible, then two neighbouring rows, then the longest free runs anywhere;
  if fewer seats are free than people, nothing is booked.

## Data file format

```
NEXTID,12
FEES,1620
SEAT,10,5,0,Usman,M,Group of 4
```

One `SEAT` line per booked seat: booking ID, row (0 to 9), column (0 to 3), name, gender, preference.
A damaged line or a second booking of the same seat is skipped with a warning, so a reload can never
create a double booking.
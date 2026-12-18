package HotelReservationSystem;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Scanner;
import java.util.regex.Pattern;

/**
 * Hotel Reservation System (console based)
 *
 * Classes (OOP design):
 *   RoomType       - room categories (Standard / Deluxe / Suite) with rate and amenities
 *   Room           - one physical room
 *   Guest          - guest contact details
 *   Payment        - result of a (simulated) payment
 *   Booking        - a reservation (dates, room, guest, payment, status)
 *   Hotel          - rooms + bookings, search / book / cancel logic
 *   BookingStore   - file I/O: saves and loads bookings (bookings.txt)
 *   PaymentGateway - payment simulation (card / UPI / net banking)
 *   Input          - safe console input helpers
 *   HotelReservationSystem - menu (main class)
 *
 * Save this file as HotelReservationSystem.java
 */
public class HotelReservationSystem {

    private static final Hotel hotel = new Hotel("Grand Java Hotel");
    private static final String DATA_FILE = "bookings.txt";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");

    public static void main(String[] args) {
        try {
            BookingStore.load(hotel, DATA_FILE);
        } catch (IOException e) {
            System.out.println("Could not read saved bookings: " + e.getMessage());
        }

        System.out.println("=============================================");
        System.out.println("   WELCOME TO " + hotel.getName().toUpperCase());
        System.out.println("=============================================");

        int choice;
        do {
            printMenu();
            choice = Input.readInt("Enter your choice: ", 0, 7);
            switch (choice) {
                case 1:
                    showRoomCategories();
                    break;
                case 2:
                    searchRooms();
                    break;
                case 3:
                    bookRoom();
                    break;
                case 4:
                    viewBooking();
                    break;
                case 5:
                    myBookings();
                    break;
                case 6:
                    cancelBooking();
                    break;
                case 7:
                    occupancyReport();
                    break;
                case 0:
                    System.out.println("Thank you for visiting. Goodbye!");
                    break;
                default:
                    break;
            }
        } while (choice != 0);
    }

    private static void printMenu() {
        System.out.println("\n============== MAIN MENU ==============");
        System.out.println("1. View room categories & rates");
        System.out.println("2. Search available rooms");
        System.out.println("3. Book a room");
        System.out.println("4. View booking details");
        System.out.println("5. My bookings (by phone number)");
        System.out.println("6. Cancel a booking");
        System.out.println("7. Room availability on a date");
        System.out.println("0. Exit");
        System.out.println("=======================================");
    }

    // ------------------------------------------------------------------
    // 1. Room categories
    // ------------------------------------------------------------------
    private static void showRoomCategories() {
        System.out.println("\n=========== ROOM CATEGORIES ===========");
        for (RoomType t : RoomType.values()) {
            System.out.printf("%s  -  Rs. %,.2f per night  (%d rooms)%n",
                    t.getLabel(), t.getRate(), hotel.countRooms(t));
            System.out.println("   " + t.getAmenities());
        }
        System.out.println("GST of " + (int) (Booking.GST_RATE * 100) + "% is added to the room charges.");
        System.out.println("=======================================");
    }

    // ------------------------------------------------------------------
    // 2. Search
    // ------------------------------------------------------------------
    private static void searchRooms() {
        LocalDate in = Input.readDate("Check-in date  (yyyy-MM-dd): ");
        LocalDate out = Input.readDate("Check-out date (yyyy-MM-dd): ");
        if (!validDates(in, out)) return;
        RoomType type = chooseType(true);
        List<Room> found = hotel.searchAvailable(type, in, out);
        printAvailableRooms(found, in, out);
    }

    private static void printAvailableRooms(List<Room> rooms, LocalDate in, LocalDate out) {
        if (rooms.isEmpty()) {
            System.out.println("Sorry, no rooms are available for these dates.");
            return;
        }
        long nights = ChronoUnit.DAYS.between(in, out);
        System.out.println("\nAvailable rooms from " + in.format(DATE_FMT) + " to " + out.format(DATE_FMT)
                + " (" + nights + " night(s)):");
        System.out.printf("%-6s %-10s %12s %14s%n", "Room", "Category", "Per night", "Stay total*");
        System.out.println("------------------------------------------------");
        for (Room r : rooms) {
            double total = Booking.totalFor(r, nights);
            System.out.printf("%-6d %-10s %12.2f %14.2f%n",
                    r.getNumber(), r.getType().getLabel(), r.getType().getRate(), total);
        }
        System.out.println("(* includes GST)");
    }

    // ------------------------------------------------------------------
    // 3. Book
    // ------------------------------------------------------------------
    private static void bookRoom() {
        System.out.println("\n----------- NEW BOOKING -----------");
        LocalDate in = Input.readDate("Check-in date  (yyyy-MM-dd): ");
        LocalDate out = Input.readDate("Check-out date (yyyy-MM-dd): ");
        if (!validDates(in, out)) return;

        RoomType type = chooseType(true);
        List<Room> available = hotel.searchAvailable(type, in, out);
        printAvailableRooms(available, in, out);
        if (available.isEmpty()) return;

        Room room = null;
        while (room == null) {
            int no = Input.readInt("Enter the room number to book (0 to go back): ", 0, 9999);
            if (no == 0) return;
            for (Room r : available) {
                if (r.getNumber() == no) room = r;
            }
            if (room == null) System.out.println("That room is not in the available list. Try again.");
        }

        System.out.println("\nGuest details");
        String name = Input.readNonEmpty("Full name: ");
        String phone = Input.readPhone("Phone number (10 digits): ");
        String email = Input.readEmail("Email: ");
        Guest guest = new Guest(name, phone, email);

        long nights = ChronoUnit.DAYS.between(in, out);
        double base = Booking.baseFor(room, nights);
        double gst = Booking.round2(base * Booking.GST_RATE);
        double total = Booking.totalFor(room, nights);

        System.out.println("\n-------------- BILL --------------");
        System.out.printf("Room %d (%s) x %d night(s) : Rs. %,.2f%n",
                room.getNumber(), room.getType().getLabel(), nights, base);
        System.out.printf("GST (%d%%)                    : Rs. %,.2f%n", (int) (Booking.GST_RATE * 100), gst);
        System.out.printf("TOTAL TO PAY                 : Rs. %,.2f%n", total);
        System.out.println("----------------------------------");

        if (!Input.confirm("Proceed to payment?")) {
            System.out.println("Booking cancelled. Nothing was charged.");
            return;
        }

        Payment payment = PaymentGateway.collectPayment(total);
        if (payment == null) {
            System.out.println("Payment not completed. Booking was NOT made.");
            return;
        }

        // re-check availability just before confirming
        if (!hotel.isAvailable(room, in, out)) {
            System.out.println("Sorry, this room has just been taken. Your payment will be refunded.");
            return;
        }

        Booking b = hotel.createBooking(guest, room, in, out, payment);
        save();
        System.out.println("\nPayment successful! Your booking is CONFIRMED.");
        b.printDetails();
    }

    // ------------------------------------------------------------------
    // 4. View booking
    // ------------------------------------------------------------------
    private static void viewBooking() {
        String id = Input.readNonEmpty("Enter booking ID (e.g. HB1001): ").toUpperCase();
        Booking b = hotel.findBooking(id);
        if (b == null) {
            System.out.println("No booking found with ID " + id + ".");
            return;
        }
        b.printDetails();
    }

    // ------------------------------------------------------------------
    // 5. My bookings
    // ------------------------------------------------------------------
    private static void myBookings() {
        String phone = Input.readPhone("Enter your phone number: ");
        List<Booking> list = hotel.findByPhone(phone);
        if (list.isEmpty()) {
            System.out.println("No bookings found for this phone number.");
            return;
        }
        System.out.println("\n=================== YOUR BOOKINGS ===================");
        System.out.printf("%-8s %-6s %-10s %-12s %-12s %-10s %12s%n",
                "ID", "Room", "Category", "Check-in", "Check-out", "Status", "Amount");
        System.out.println("-----------------------------------------------------");
        for (Booking b : list) {
            System.out.printf("%-8s %-6d %-10s %-12s %-12s %-10s %12.2f%n",
                    b.getId(), b.getRoom().getNumber(), b.getRoom().getType().getLabel(),
                    b.getCheckIn().format(DATE_FMT), b.getCheckOut().format(DATE_FMT),
                    b.getStatus(), b.getPayment().getAmount());
        }
        System.out.println("=====================================================");
    }

    // ------------------------------------------------------------------
    // 6. Cancel
    // ------------------------------------------------------------------
    private static void cancelBooking() {
        String id = Input.readNonEmpty("Enter booking ID to cancel: ").toUpperCase();
        Booking b = hotel.findBooking(id);
        if (b == null) {
            System.out.println("No booking found with ID " + id + ".");
            return;
        }
        String phone = Input.readPhone("Enter the phone number used for the booking: ");
        if (!b.getGuest().getPhone().equals(phone)) {
            System.out.println("Phone number does not match this booking. Cancellation denied.");
            return;
        }
        if (b.getStatus() == Booking.Status.CANCELLED) {
            System.out.println("This booking is already cancelled.");
            return;
        }
        LocalDate today = LocalDate.now();
        if (b.getCheckIn().isBefore(today)) {
            System.out.println("This stay has already started or finished and cannot be cancelled.");
            return;
        }

        b.printDetails();
        System.out.println("Cancellation policy:");
        System.out.println("  - 2 or more days before check-in : 100% refund");
        System.out.println("  - 1 day before check-in          :  50% refund");
        System.out.println("  - on the day of check-in         :  no refund");
        double refund = b.calculateRefund(today);
        System.out.printf("Refund for this cancellation: Rs. %,.2f%n", refund);

        if (!Input.confirm("Do you really want to cancel this booking?")) {
            System.out.println("Cancellation aborted. Your booking is unchanged.");
            return;
        }
        b.cancel(refund);
        save();
        System.out.println("Booking " + b.getId() + " has been CANCELLED.");
        if (refund > 0) {
            System.out.printf("Rs. %,.2f will be refunded to your original payment method (%s).%n",
                    refund, b.getPayment().getReference());
        }
    }

    // ------------------------------------------------------------------
    // 7. Occupancy
    // ------------------------------------------------------------------
    private static void occupancyReport() {
        LocalDate date = Input.readDate("Date to check (yyyy-MM-dd): ");
        System.out.println("\n======= ROOM STATUS ON " + date.format(DATE_FMT).toUpperCase() + " =======");
        System.out.printf("%-6s %-10s %-12s %-10s%n", "Room", "Category", "Status", "Booking");
        System.out.println("----------------------------------------");
        int free = 0;
        for (Room r : hotel.getRooms()) {
            Booking b = hotel.getActiveBooking(r, date);
            if (b == null) {
                free++;
                System.out.printf("%-6d %-10s %-12s %-10s%n", r.getNumber(), r.getType().getLabel(), "Available", "-");
            } else {
                System.out.printf("%-6d %-10s %-12s %-10s%n", r.getNumber(), r.getType().getLabel(), "Booked", b.getId());
            }
        }
        System.out.println("----------------------------------------");
        System.out.println(free + " of " + hotel.getRooms().size() + " rooms available.");
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------
    private static boolean validDates(LocalDate in, LocalDate out) {
        if (in.isBefore(LocalDate.now())) {
            System.out.println("Check-in date cannot be in the past.");
            return false;
        }
        if (!out.isAfter(in)) {
            System.out.println("Check-out date must be after the check-in date.");
            return false;
        }
        if (ChronoUnit.DAYS.between(in, out) > 30) {
            System.out.println("You can book a maximum of 30 nights at a time.");
            return false;
        }
        return true;
    }

    /** Returns the chosen type, or null for "any" when allowAny is true. */
    private static RoomType chooseType(boolean allowAny) {
        System.out.println("Room category:");
        RoomType[] types = RoomType.values();
        for (int i = 0; i < types.length; i++) {
            System.out.printf("  %d. %s (Rs. %,.2f / night)%n", i + 1, types[i].getLabel(), types[i].getRate());
        }
        if (allowAny) System.out.println("  " + (types.length + 1) + ". Any category");
        int max = allowAny ? types.length + 1 : types.length;
        int c = Input.readInt("Choose: ", 1, max);
        return c <= types.length ? types[c - 1] : null;
    }

    private static void save() {
        try {
            BookingStore.save(hotel, DATA_FILE);
        } catch (IOException e) {
            System.out.println("Warning: could not save bookings to file: " + e.getMessage());
        }
    }
}

// =====================================================================
// RoomType
// =====================================================================
enum RoomType {
    STANDARD("Standard", 2000.0, "Double bed, AC, TV, Wi-Fi"),
    DELUXE("Deluxe", 3500.0, "King bed, AC, Smart TV, Wi-Fi, mini-fridge, city view"),
    SUITE("Suite", 6000.0, "Bedroom + living area, AC, Smart TV, Wi-Fi, bathtub, free breakfast");

    private final String label;
    private final double rate;
    private final String amenities;

    RoomType(String label, double rate, String amenities) {
        this.label = label;
        this.rate = rate;
        this.amenities = amenities;
    }

    String getLabel() { return label; }
    double getRate() { return rate; }
    String getAmenities() { return amenities; }
}

// =====================================================================
// Room
// =====================================================================
class Room {
    private final int number;
    private final RoomType type;

    Room(int number, RoomType type) {
        this.number = number;
        this.type = type;
    }

    int getNumber() { return number; }
    RoomType getType() { return type; }
}

// =====================================================================
// Guest
// =====================================================================
class Guest {
    private final String name;
    private final String phone;
    private final String email;

    Guest(String name, String phone, String email) {
        this.name = name;
        this.phone = phone;
        this.email = email;
    }

    String getName() { return name; }
    String getPhone() { return phone; }
    String getEmail() { return email; }
}

// =====================================================================
// Payment
// =====================================================================
class Payment {
    private final String method;        // Card / UPI / Net Banking
    private final String reference;     // masked card, UPI id or bank name
    private final String transactionId;
    private final double amount;

    Payment(String method, String reference, String transactionId, double amount) {
        this.method = method;
        this.reference = reference;
        this.transactionId = transactionId;
        this.amount = amount;
    }

    String getMethod() { return method; }
    String getReference() { return reference; }
    String getTransactionId() { return transactionId; }
    double getAmount() { return amount; }
}

// =====================================================================
// Booking
// =====================================================================
class Booking {
    enum Status { CONFIRMED, CANCELLED }

    static final double GST_RATE = 0.12;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final String id;
    private final Guest guest;
    private final Room room;
    private final LocalDate checkIn;
    private final LocalDate checkOut;
    private final Payment payment;
    private final LocalDateTime createdAt;
    private Status status;
    private double refund;

    Booking(String id, Guest guest, Room room, LocalDate checkIn, LocalDate checkOut,
            Status status, Payment payment, double refund, LocalDateTime createdAt) {
        this.id = id;
        this.guest = guest;
        this.room = room;
        this.checkIn = checkIn;
        this.checkOut = checkOut;
        this.status = status;
        this.payment = payment;
        this.refund = refund;
        this.createdAt = createdAt;
    }

    // ----- price helpers -----
    static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
    static double baseFor(Room room, long nights) { return room.getType().getRate() * nights; }
    static double totalFor(Room room, long nights) { return round2(baseFor(room, nights) * (1 + GST_RATE)); }

    // ----- getters -----
    String getId() { return id; }
    Guest getGuest() { return guest; }
    Room getRoom() { return room; }
    LocalDate getCheckIn() { return checkIn; }
    LocalDate getCheckOut() { return checkOut; }
    Payment getPayment() { return payment; }
    LocalDateTime getCreatedAt() { return createdAt; }
    Status getStatus() { return status; }
    double getRefund() { return refund; }
    long getNights() { return ChronoUnit.DAYS.between(checkIn, checkOut); }

    /** True if this booking blocks the room for the given date range [in, out). */
    boolean overlaps(LocalDate in, LocalDate out) {
        return status == Status.CONFIRMED && in.isBefore(checkOut) && out.isAfter(checkIn);
    }

    /** Refund policy: 100% (2+ days before), 50% (1 day before), 0% (same day). */
    double calculateRefund(LocalDate today) {
        long daysBefore = ChronoUnit.DAYS.between(today, checkIn);
        if (daysBefore >= 2) return payment.getAmount();
        if (daysBefore == 1) return round2(payment.getAmount() * 0.5);
        return 0.0;
    }

    void cancel(double refundAmount) {
        this.status = Status.CANCELLED;
        this.refund = refundAmount;
    }

    void printDetails() {
        long nights = getNights();
        double base = baseFor(room, nights);
        double gst = round2(base * GST_RATE);
        System.out.println("\n================ BOOKING DETAILS ================");
        System.out.printf("%-14s: %s%n", "Booking ID", id);
        System.out.printf("%-14s: %s%n", "Status", status);
        System.out.printf("%-14s: %s%n", "Guest", guest.getName());
        System.out.printf("%-14s: %s%n", "Phone", guest.getPhone());
        System.out.printf("%-14s: %s%n", "Email", guest.getEmail());
        System.out.printf("%-14s: %d (%s)%n", "Room", room.getNumber(), room.getType().getLabel());
        System.out.printf("%-14s: %s%n", "Check-in", checkIn.format(DATE_FMT));
        System.out.printf("%-14s: %s%n", "Check-out", checkOut.format(DATE_FMT));
        System.out.printf("%-14s: %d%n", "Nights", nights);
        System.out.printf("%-14s: Rs. %,.2f%n", "Rate / night", room.getType().getRate());
        System.out.printf("%-14s: Rs. %,.2f%n", "Room charges", base);
        System.out.printf("%-14s: Rs. %,.2f%n", "GST (12%)", gst);
        System.out.printf("%-14s: Rs. %,.2f%n", "Total paid", payment.getAmount());
        System.out.printf("%-14s: %s - %s%n", "Payment", payment.getMethod(), payment.getReference());
        System.out.printf("%-14s: %s%n", "Transaction", payment.getTransactionId());
        System.out.printf("%-14s: %s%n", "Booked on", createdAt.format(TIME_FMT));
        if (status == Status.CANCELLED) {
            System.out.printf("%-14s: Rs. %,.2f%n", "Refund", refund);
        }
        System.out.println("=================================================");
    }
}

// =====================================================================
// Hotel
// =====================================================================
class Hotel {
    private final String name;
    private final List<Room> rooms = new ArrayList<>();
    private final List<Booking> bookings = new ArrayList<>();
    private int nextBookingNumber = 1001;

    Hotel(String name) {
        this.name = name;
        for (int i = 101; i <= 105; i++) rooms.add(new Room(i, RoomType.STANDARD));
        for (int i = 201; i <= 204; i++) rooms.add(new Room(i, RoomType.DELUXE));
        for (int i = 301; i <= 302; i++) rooms.add(new Room(i, RoomType.SUITE));
    }

    String getName() { return name; }
    List<Room> getRooms() { return rooms; }
    List<Booking> getBookings() { return bookings; }

    int countRooms(RoomType type) {
        int c = 0;
        for (Room r : rooms) if (r.getType() == type) c++;
        return c;
    }

    Room getRoom(int number) {
        for (Room r : rooms) if (r.getNumber() == number) return r;
        return null;
    }

    boolean isAvailable(Room room, LocalDate in, LocalDate out) {
        for (Booking b : bookings) {
            if (b.getRoom() == room && b.overlaps(in, out)) return false;
        }
        return true;
    }

    /** Rooms free for the whole stay; type == null means any category. */
    List<Room> searchAvailable(RoomType type, LocalDate in, LocalDate out) {
        List<Room> result = new ArrayList<>();
        for (Room r : rooms) {
            if (type != null && r.getType() != type) continue;
            if (isAvailable(r, in, out)) result.add(r);
        }
        return result;
    }

    Booking getActiveBooking(Room room, LocalDate date) {
        for (Booking b : bookings) {
            if (b.getRoom() == room && b.getStatus() == Booking.Status.CONFIRMED
                    && !date.isBefore(b.getCheckIn()) && date.isBefore(b.getCheckOut())) {
                return b;
            }
        }
        return null;
    }

    Booking createBooking(Guest guest, Room room, LocalDate in, LocalDate out, Payment payment) {
        String id = "HB" + (nextBookingNumber++);
        Booking b = new Booking(id, guest, room, in, out, Booking.Status.CONFIRMED, payment, 0.0, LocalDateTime.now());
        bookings.add(b);
        return b;
    }

    /** Used when loading from file. */
    void addLoadedBooking(Booking b) {
        bookings.add(b);
        try {
            int n = Integer.parseInt(b.getId().substring(2));
            if (n >= nextBookingNumber) nextBookingNumber = n + 1;
        } catch (RuntimeException e) {
            // ignore ids that do not follow the HBnnnn pattern
        }
    }

    Booking findBooking(String id) {
        for (Booking b : bookings) if (b.getId().equalsIgnoreCase(id)) return b;
        return null;
    }

    List<Booking> findByPhone(String phone) {
        List<Booking> list = new ArrayList<>();
        for (Booking b : bookings) if (b.getGuest().getPhone().equals(phone)) list.add(b);
        return list;
    }
}

// =====================================================================
// BookingStore : file I/O
// =====================================================================
class BookingStore {

    private static String clean(String s) {
        return s.replace("|", " ").replace("\n", " ").trim();
    }

    static void save(Hotel hotel, String path) throws IOException {
        try (PrintWriter pw = new PrintWriter(new FileWriter(path))) {
            for (Booking b : hotel.getBookings()) {
                Guest g = b.getGuest();
                Payment p = b.getPayment();
                pw.println(String.join("|",
                        b.getId(),
                        clean(g.getName()),
                        g.getPhone(),
                        clean(g.getEmail()),
                        String.valueOf(b.getRoom().getNumber()),
                        b.getCheckIn().toString(),
                        b.getCheckOut().toString(),
                        b.getStatus().name(),
                        clean(p.getMethod()),
                        clean(p.getReference()),
                        p.getTransactionId(),
                        String.valueOf(p.getAmount()),
                        String.valueOf(b.getRefund()),
                        b.getCreatedAt().toString()));
            }
        }
    }

    static void load(Hotel hotel, String path) throws IOException {
        File f = new File(path);
        if (!f.exists()) return;
        try (BufferedReader br = new BufferedReader(new FileReader(f))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                try {
                    String[] p = line.split("\\|", -1);
                    Room room = hotel.getRoom(Integer.parseInt(p[4]));
                    if (room == null) continue;
                    Guest guest = new Guest(p[1], p[2], p[3]);
                    Payment payment = new Payment(p[8], p[9], p[10], Double.parseDouble(p[11]));
                    Booking b = new Booking(p[0], guest, room,
                            LocalDate.parse(p[5]), LocalDate.parse(p[6]),
                            Booking.Status.valueOf(p[7]), payment,
                            Double.parseDouble(p[12]), LocalDateTime.parse(p[13]));
                    hotel.addLoadedBooking(b);
                } catch (RuntimeException e) {
                    System.out.println("Skipped a damaged line in " + path);
                }
            }
        }
    }
}

// =====================================================================
// PaymentGateway : payment simulation
// =====================================================================
class PaymentGateway {
    private static final Random random = new Random();
    private static final Pattern CARD = Pattern.compile("\\d{16}");
    private static final Pattern EXPIRY = Pattern.compile("(0[1-9]|1[0-2])/(\\d{2})");
    private static final Pattern CVV = Pattern.compile("\\d{3}");
    private static final Pattern UPI = Pattern.compile("[\\w.\\-]{2,}@[A-Za-z]{2,}");
    private static final String[] BANKS = {"State Bank of India", "HDFC Bank", "ICICI Bank", "Axis Bank"};

    /** Returns a successful Payment, or null if the user gives up. */
    static Payment collectPayment(double amount) {
        while (true) {
            System.out.println("\nSelect payment method:");
            System.out.println("  1. Credit / Debit card");
            System.out.println("  2. UPI");
            System.out.println("  3. Net banking");
            System.out.println("  0. Cancel");
            int c = Input.readInt("Choice: ", 0, 3);

            String method;
            String reference;
            if (c == 0) {
                return null;
            } else if (c == 1) {
                method = "Card";
                reference = readCard();
            } else if (c == 2) {
                method = "UPI";
                reference = readUpi();
            } else {
                method = "Net Banking";
                reference = readBank();
            }

            System.out.printf("Paying Rs. %,.2f via %s%n", amount, method);
            if (simulateProcessing()) {
                String txn = "TXN" + (10000000 + random.nextInt(90000000));
                System.out.println("Payment approved. Transaction ID: " + txn);
                return new Payment(method, reference, txn, amount);
            }
            System.out.println("Payment FAILED (declined by the bank - this is a simulation).");
            if (!Input.confirm("Try again?")) return null;
        }
    }

    private static String readCard() {
        String number;
        while (true) {
            number = Input.readNonEmpty("Card number (16 digits): ").replaceAll("[\\s-]", "");
            if (CARD.matcher(number).matches()) break;
            System.out.println("Invalid card number. It must be exactly 16 digits.");
        }
        while (true) {
            String exp = Input.readNonEmpty("Expiry (MM/YY): ");
            java.util.regex.Matcher m = EXPIRY.matcher(exp);
            if (!m.matches()) {
                System.out.println("Invalid format. Example: 08/29");
                continue;
            }
            YearMonth ym = YearMonth.of(2000 + Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)));
            if (ym.isBefore(YearMonth.now())) {
                System.out.println("This card has expired.");
                continue;
            }
            break;
        }
        while (true) {
            String cvv = Input.readNonEmpty("CVV (3 digits): ");
            if (CVV.matcher(cvv).matches()) break;
            System.out.println("Invalid CVV.");
        }
        return "Card ending " + number.substring(12);
    }

    private static String readUpi() {
        while (true) {
            String id = Input.readNonEmpty("UPI ID (e.g. name@bank): ");
            if (UPI.matcher(id).matches()) return id;
            System.out.println("Invalid UPI ID.");
        }
    }

    private static String readBank() {
        System.out.println("Select your bank:");
        for (int i = 0; i < BANKS.length; i++) System.out.println("  " + (i + 1) + ". " + BANKS[i]);
        int b = Input.readInt("Bank: ", 1, BANKS.length);
        return BANKS[b - 1];
    }

    /** Fake processing delay; about 5% of payments fail so that failure handling can be seen. */
    private static boolean simulateProcessing() {
        System.out.print("Processing payment");
        for (int i = 0; i < 3; i++) {
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            System.out.print(".");
        }
        System.out.println();
        return random.nextInt(100) >= 5;
    }
}

// =====================================================================
// Input : safe console input helpers
// =====================================================================
class Input {
    private static final Scanner sc = new Scanner(System.in);
    private static final Pattern PHONE = Pattern.compile("\\d{10}");

    static String readLine(String prompt) {
        System.out.print(prompt);
        return sc.hasNextLine() ? sc.nextLine().trim() : "";
    }

    static String readNonEmpty(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (!s.isEmpty()) return s;
            System.out.println("This field cannot be empty.");
        }
    }

    static int readInt(String prompt, int min, int max) {
        while (true) {
            String s = readLine(prompt);
            try {
                int v = Integer.parseInt(s);
                if (v >= min && v <= max) return v;
            } catch (NumberFormatException e) {
                // fall through to message
            }
            System.out.println("Please enter a number between " + min + " and " + max + ".");
        }
    }

    static LocalDate readDate(String prompt) {
        while (true) {
            String s = readLine(prompt);
            try {
                return LocalDate.parse(s);
            } catch (DateTimeParseException e) {
                System.out.println("Invalid date. Use the format yyyy-MM-dd, for example 2026-12-25.");
            }
        }
    }

    static String readPhone(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (PHONE.matcher(s).matches()) return s;
            System.out.println("Phone number must be exactly 10 digits.");
        }
    }

    static String readEmail(String prompt) {
        while (true) {
            String s = readLine(prompt);
            if (s.contains("@") && s.indexOf('.', s.indexOf('@')) > 0 && !s.contains(" ")) return s;
            System.out.println("Please enter a valid email address.");
        }
    }

    static boolean confirm(String question) {
        while (true) {
            String s = readLine(question + " (y/n): ").toLowerCase();
            if (s.equals("y") || s.equals("yes")) return true;
            if (s.equals("n") || s.equals("no")) return false;
            System.out.println("Please type y or n.");
        }
    }
}

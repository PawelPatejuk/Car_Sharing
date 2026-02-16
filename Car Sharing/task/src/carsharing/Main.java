package carsharing;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static Scanner scanner = new Scanner(System.in);
    public static String DB_URL;

    public static void main(String[] args) throws SQLException, ClassNotFoundException {
        DB_URL = "jdbc:h2:./src/carsharing/db/" + (args.length > 0 ? args[1] : "carsharing");

        initDatabase();

        menu();
    }

    public static void initDatabase() throws SQLException {
        initDatabaseCompany();
        initDatabaseCar();
        initDatabaseCustomer();
    }

    public static void initDatabaseCompany() throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS COMPANY (" +
                "ID INT PRIMARY KEY AUTO_INCREMENT, " +
                "NAME VARCHAR(1024) UNIQUE NOT NULL)";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            conn.setAutoCommit(true);
            Statement stmt = conn.createStatement();
            stmt.executeUpdate(sql);
        }
    }

    public static void initDatabaseCar() throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS CAR (" +
                     "ID INT PRIMARY KEY AUTO_INCREMENT, " +
                     "NAME VARCHAR(1024) UNIQUE NOT NULL, " +
                     "COMPANY_ID INT NOT NULL, " +
                     "FOREIGN KEY (COMPANY_ID) REFERENCES COMPANY(ID))";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            conn.setAutoCommit(true);
            Statement stmt = conn.createStatement();
            stmt.executeUpdate(sql);
        }
    }

    public static void initDatabaseCustomer() throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS CUSTOMER (" +
                     "ID INT PRIMARY KEY AUTO_INCREMENT, " +
                     "NAME VARCHAR(1024) UNIQUE NOT NULL, " +
                     "RENTED_CAR_ID INT DEFAULT NULL, " +
                     "FOREIGN KEY (RENTED_CAR_ID) REFERENCES CAR(ID))";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            conn.setAutoCommit(true);
            Statement stmt = conn.createStatement();
            stmt.executeUpdate(sql);
        }
    }

    public static void menu() throws SQLException {
        while (true) {
            System.out.println("""
                    1. Log in as a manager
                    2. Log in as a customer
                    3. Create a customer
                    0. Exit""");
            switch (scanner.nextLine()) {
                case "1" -> managerLogin();
                case "2" -> customerLogin();
                case "3" -> createCustomer();
                case "0" -> {
                    System.out.println("Bye!");
                    return;
                }
            }
        }
    }

    public static void managerLogin() throws SQLException {
        while (true) {
            System.out.println("""
                    \n1. Company list
                    2. Create a company
                    0. Back""");
            switch (scanner.nextLine()) {
                case "1" -> listCompanies();
                case "2" -> createCompany();
                case "0" -> {
                    return;
                }
            }
        }
    }

    public static void customerLogin() throws SQLException {
        while (true) {
            System.out.println("\nChoose a customer:");
            if (!customerList()) return;
            int customerId = Integer.parseInt(scanner.nextLine());
            if (customerId == 0) return;
            customerMenu(customerId);
        }
    }

    public static void customerMenu(int customerId) throws SQLException {
        while (true) {
            System.out.println("""
                    \n1. Rent a car
                    2. Return a rented car
                    3. My rented car
                    0. Back""");
            switch (scanner.nextLine()) {
                case "1" -> rentCar(customerId);
                case "2" -> returnCar(customerId);
                case "3" -> myRentedCar(customerId);
                case "0" -> {
                    return;
                }
            }
        }
    }

    public static void rentCar(int customerId) throws SQLException {
        String sql = "SELECT * FROM CUSTOMER WHERE ID = ?";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, customerId);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next() && rs.getObject("RENTED_CAR_ID") != null) {
                System.out.println("You've already rented a car!");
                return;
            }
        }

        if (!companyList()) return;
        int companyId = Integer.parseInt(scanner.nextLine());
        if (companyId == 0) return;
        if (areAllCarsRented(companyId)) {
            sql = "SELECT NAME FROM COMPANY WHERE ID = ?";
            try (Connection conn = DriverManager.getConnection(DB_URL)) {
                PreparedStatement pstmt = conn.prepareStatement(sql);
                pstmt.setInt(1, companyId);
                ResultSet rs = pstmt.executeQuery();
                System.out.printf("No available cars in the %s company\n", rs.getString("NAME"));
                return;
            }
        }

        List<String> availableCars = availableCarList(companyId);
        int option = Integer.parseInt(scanner.nextLine());
        if (option == 0) return;
        int carId = getRealCarIndex(companyId, option);

        sql = "UPDATE CUSTOMER SET RENTED_CAR_ID = ? WHERE ID = ?";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, carId);
            pstmt.setInt(2, customerId);
            pstmt.executeUpdate();
        }

        System.out.printf("You rented '%s'\n", availableCars.get(option - 1));
    }

    public static int getRealCarIndex (int companyId, int index) throws SQLException {
        String sql = "SELECT * FROM CAR WHERE COMPANY_ID = ?";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, companyId);
            ResultSet rs = pstmt.executeQuery();
            int i = 0;
            while (rs.next()) {
                int carId = rs.getInt("ID");
                if (!isCarRented(carId)) {
                    i++;
                    if (i == index)  return carId;
                }
            }
        }
        return 0;
    }

    public static List<String> availableCarList(int companyId) throws SQLException {
            System.out.println("\nChoose a car:");

            List<String> availableCars = new ArrayList<>();

           String sql = "SELECT * FROM CAR WHERE COMPANY_ID = ?";

           try (Connection conn = DriverManager.getConnection(DB_URL)) {
               PreparedStatement pstmt = conn.prepareStatement(sql);
               pstmt.setInt(1, companyId);
               ResultSet rs = pstmt.executeQuery();
               int i = 1;
               while (rs.next()) {
                   if (!isCarRented(rs.getInt("ID"))) {
                        String name = rs.getString("NAME");
                        System.out.println(i++ + ". " + name);
                        availableCars.add(name);
                   }
               }
           }

           return availableCars;
    }

    public static boolean areAllCarsRented(int companyId) throws SQLException {
        String sql = "SELECT * FROM CAR WHERE COMPANY_ID = ?";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, companyId);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                int carId = rs.getInt("ID");
                if (!isCarRented(carId)) return false;
            }
        }

        return true;
    }

    public static boolean isCarRented(int carId) throws SQLException {
        String sql = "SELECT 1 FROM CUSTOMER WHERE RENTED_CAR_ID = ? LIMIT 1";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, carId);
            ResultSet rs = pstmt.executeQuery();
            return rs.next();
        }
    }

    public static void returnCar(int customerId) throws SQLException {
        String sql = "SELECT * FROM CUSTOMER WHERE ID = ?";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, customerId);
            ResultSet rs = pstmt.executeQuery();
            if (!rs.next() || rs.getObject("RENTED_CAR_ID") == null) {
                System.out.println("You didn't rent a car!");
                return;
            }

            sql = "UPDATE CUSTOMER SET RENTED_CAR_ID = NULL WHERE ID = ?";

            pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, customerId);
            pstmt.executeUpdate();
        }
        System.out.println("You've returned a rented car!");
    }

    public static void myRentedCar(int customerId) throws SQLException {
        String sql = "SELECT * FROM CUSTOMER WHERE ID = ?";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, customerId);
            ResultSet rs = pstmt.executeQuery();
            if (!rs.next() || rs.getObject("RENTED_CAR_ID") == null) {
                System.out.println("You didn't rent a car!");
                return;
            }

            int carId = rs.getInt("RENTED_CAR_ID");

            sql = "SELECT * FROM CAR WHERE ID = ?";

            pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, carId);
            rs = pstmt.executeQuery();

            if (!rs.next()) {
                System.out.println("Car doesn't exist!");
                return;
            }

            System.out.println("Your rented car:");
            System.out.println(rs.getString("NAME"));
            int companyId = rs.getInt("COMPANY_ID");


            sql = "SELECT * FROM COMPANY WHERE ID = ?";

            pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, companyId);
            rs = pstmt.executeQuery();

            if (rs.next()) {
                System.out.println("Company:");
                System.out.println(rs.getString("NAME"));
            }
        }
    }

    public static boolean customerList() throws SQLException {
        String sql = "SELECT 1 FROM CUSTOMER LIMIT 1";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            if (!rs.next()) {
                System.out.println("The customer list is empty!");
                return false;
            }
        }

        sql = "SELECT * FROM CUSTOMER";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            while (rs.next()) {
                System.out.println(rs.getInt("ID") + ". " + rs.getString("NAME"));
            }
        }
        System.out.println("0. Back");
        return true;
    }

    public static void createCustomer() throws SQLException {
        System.out.println("Enter the customer name:");
        String customerName = scanner.nextLine();

        String sql = "INSERT INTO CUSTOMER (NAME) VALUES (?)";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, customerName);
            pstmt.executeUpdate();
        }

        System.out.println("The customer was added!");
    }

    public static boolean companyList() throws SQLException {
        String sql = "SELECT 1 FROM COMPANY LIMIT 1";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);
            if (!rs.next()) {
                System.out.println("The company list is empty!");
                return false;
            }
        }

        sql = "SELECT * FROM COMPANY";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);

            System.out.println("\nChoose a company:");
            while (rs.next()) {
                System.out.println(rs.getString("ID") + ". " + rs.getString("NAME"));
            }
            System.out.println("0. Back");
        }
        return true;
    }

    public static void listCompanies() throws SQLException {
        if (!companyList()) return;

        String input = scanner.nextLine();
        if (input.equals("0")) return;
        companyMenu(Integer.parseInt(input));
    }

    public static String getCompanyName(int id) throws SQLException {
        String sql = "SELECT NAME FROM COMPANY WHERE ID = " + id;

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);

            if (rs.next()) {
                return rs.getString("NAME");
            }
        }

        return "No company with given ID";
    }

    public static void companyMenu(int id) throws SQLException {
        while (true) {
            System.out.printf("""
                    \n%s company:
                    1. Car list
                    2. Create a car
                    0. Back
                    """,
                    getCompanyName(id));

            switch (scanner.nextLine()) {
                case "1" -> carList(id);
                case "2" -> createCar(id);
                case "0" -> {
                    return;
                }
            }
        }
    }

    public static void carList(int id) throws SQLException {
        String sql = "SELECT 1 FROM CAR WHERE COMPANY_ID = ? LIMIT 1";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setInt(1, id);
            ResultSet rs = pstmt.executeQuery();
            if (!rs.next()) {
                System.out.println("The car list is empty!");
                return;
            }
        }

        sql = "SELECT * FROM CAR WHERE COMPANY_ID = " + id;

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            Statement stmt = conn.createStatement();
            ResultSet rs = stmt.executeQuery(sql);

            int i = 1;
            while (rs.next()) {
                System.out.println(i++ + ". " + rs.getString("NAME"));
            }
        }
    }

    public static void createCar(int id) throws SQLException {
        System.out.println("\nEnter the car name:");
        String name = scanner.nextLine();

        String sql = "INSERT INTO CAR (NAME, COMPANY_ID) VALUES (?, ?)";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, name);
            pstmt.setInt(2, id);
            pstmt.executeUpdate();
            System.out.println("The car was added!");
        }
    }

    public static void createCompany() throws SQLException {
        System.out.println("\nEnter the company name:");
        String name = scanner.nextLine();

        String sql = "INSERT INTO COMPANY (NAME) VALUES (?)";

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, name);
            pstmt.executeUpdate();
            System.out.println("The company was created!");
        }
    }
}
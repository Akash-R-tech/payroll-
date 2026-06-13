import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Employee Payroll Management System — all code in one file.
 * Run web app:  javac PayrollApp.java && java PayrollApp
 * Run console:  java PayrollApp cli
 */
public class PayrollApp {

    public static void main(String[] args) throws IOException {
        if (args.length > 0 && ("cli".equalsIgnoreCase(args[0]) || "--cli".equalsIgnoreCase(args[0]))) {
            runConsole();
            return;
        }
        int port = 8080;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        new PayrollServer().start(port);
    }

    // ==================== CONSOLE APP ====================

    private static void runConsole() {
        PayrollService service = PayrollService.getInstance();
        AttendanceManager attendance = service.getAttendanceManager();
        PayrollManager payroll = service.getPayrollManager();
        Scanner sc = new Scanner(System.in);

        while (true) {
            printMenu();
            int choice = readInt(sc, "Choice");

            switch (choice) {
                case 1 -> addEmployee(sc, payroll);
                case 2 -> listEmployees(payroll, attendance);
                case 3 -> recordAttendance(sc, attendance, payroll);
                case 4 -> addBonus(sc, payroll);
                case 5 -> addDeduction(sc, payroll);
                case 6 -> calculateSalary(sc, payroll, attendance);
                case 7 -> System.out.println(payroll.generateReport());
                case 8 -> editEmployee(sc, payroll);
                case 9 -> removeEmployee(sc, payroll);
                case 10 -> {
                    System.out.println("Exiting. Goodbye!");
                    sc.close();
                    return;
                }
                default -> System.out.println("Invalid choice. Please enter 1-10.");
            }
        }
    }

    private static void printMenu() {
        System.out.println("\n=== Employee Payroll Management System ===");
        System.out.println("1. Add employee");
        System.out.println("2. List employees");
        System.out.println("3. Record attendance hours");
        System.out.println("4. Add bonus");
        System.out.println("5. Add deduction");
        System.out.println("6. Calculate salary for employee");
        System.out.println("7. Generate payroll report");
        System.out.println("8. Edit employee");
        System.out.println("9. Remove employee");
        System.out.println("10. Exit");
    }

    private static void addEmployee(Scanner sc, PayrollManager payroll) {
        System.out.println("\nEmployee type:");
        System.out.println("1. Full-Time (monthly salary)");
        System.out.println("2. Part-Time (hourly rate)");
        int type = readInt(sc, "Type");

        System.out.print("Name: ");
        String name = sc.nextLine().trim();
        if (name.isEmpty()) {
            System.out.println("Name cannot be empty.");
            return;
        }

        Employee employee;
        if (type == 1) {
            double salary = readDouble(sc, "Monthly salary");
            employee = new FullTimeEmployee(name, salary);
        } else if (type == 2) {
            double rate = readDouble(sc, "Hourly rate");
            employee = new PartTimeEmployee(name, rate);
        } else {
            System.out.println("Invalid employee type.");
            return;
        }

        payroll.addEmployee(employee);
        System.out.println("Added: " + employee);
    }

    private static void listEmployees(PayrollManager payroll, AttendanceManager attendance) {
        List<Employee> employees = payroll.getAllEmployees();
        if (employees.isEmpty()) {
            System.out.println("No employees registered.");
            return;
        }
        System.out.printf("%n%-8s %-20s %-12s %-8s%n", "EmpID", "Name", "Type", "Hours");
        System.out.println("-".repeat(52));
        for (Employee e : employees) {
            int hours = attendance.getHours(e.getId());
            System.out.printf("%-8d %-20s %-12s %-8d%n",
                    e.getId(), e.getName(), e.getEmployeeType(), hours);
        }
    }

    private static void recordAttendance(Scanner sc, AttendanceManager attendance, PayrollManager payroll) {
        int id = readInt(sc, "Employee ID");
        if (payroll.findEmployee(id) == null) {
            System.out.println("Employee not found.");
            return;
        }
        int hours = readInt(sc, "Hours to add");
        if (hours < 0) {
            System.out.println("Hours cannot be negative.");
            return;
        }
        attendance.recordHours(id, hours);
        System.out.println("Recorded. Total hours: " + attendance.getHours(id));
    }

    private static void addBonus(Scanner sc, PayrollManager payroll) {
        int id = readInt(sc, "Employee ID");
        double amount = readDouble(sc, "Bonus amount");
        if (!payroll.addBonus(id, amount)) {
            System.out.println("Employee not found.");
            return;
        }
        System.out.println("Bonus added.");
    }

    private static void addDeduction(Scanner sc, PayrollManager payroll) {
        int id = readInt(sc, "Employee ID");
        double amount = readDouble(sc, "Deduction amount");
        if (!payroll.addDeduction(id, amount)) {
            System.out.println("Employee not found.");
            return;
        }
        System.out.println("Deduction added.");
    }

    private static void editEmployee(Scanner sc, PayrollManager payroll) {
        int id = readInt(sc, "Employee ID");
        Employee existing = payroll.findEmployee(id);
        if (existing == null) {
            System.out.println("Employee not found.");
            return;
        }

        System.out.println("Current: " + existing);
        System.out.print("New name (leave blank to keep): ");
        String name = sc.nextLine().trim();
        if (name.isEmpty()) {
            name = existing.getName();
        }

        System.out.println("Employee type:");
        System.out.println("1. Full-Time (monthly salary)");
        System.out.println("2. Part-Time (hourly rate)");
        int type = readInt(sc, "Type");

        String employeeType;
        double payAmount;
        if (type == 1) {
            employeeType = "full-time";
            double currentSalary = existing instanceof FullTimeEmployee ft ? ft.getMonthlySalary() : 0;
            System.out.println("Enter monthly salary (-1 to keep current): ");
            double salary = readDouble(sc, "Monthly salary");
            payAmount = salary < 0 ? currentSalary : salary;
            if (payAmount < 0) {
                payAmount = readDouble(sc, "Monthly salary");
            }
        } else if (type == 2) {
            employeeType = "part-time";
            double currentRate = existing instanceof PartTimeEmployee pt ? pt.getHourlyRate() : 0;
            System.out.println("Enter hourly rate (-1 to keep current): ");
            double rate = readDouble(sc, "Hourly rate");
            payAmount = rate < 0 ? currentRate : rate;
            if (payAmount < 0) {
                payAmount = readDouble(sc, "Hourly rate");
            }
        } else {
            System.out.println("Invalid employee type.");
            return;
        }

        System.out.println("Enter bonus total (-1 to keep current): ");
        double bonusInput = readDouble(sc, "Bonus");
        double bonus = bonusInput < 0 ? existing.getBonus() : bonusInput;

        System.out.println("Enter deductions total (-1 to keep current): ");
        double deductionsInput = readDouble(sc, "Deductions");
        double deductions = deductionsInput < 0 ? existing.getDeductions() : deductionsInput;

        if (!payroll.updateEmployee(id, name, employeeType, payAmount, bonus, deductions)) {
            System.out.println("Unable to update employee.");
            return;
        }
        System.out.println("Updated: " + payroll.findEmployee(id));
    }

    private static void removeEmployee(Scanner sc, PayrollManager payroll) {
        int id = readInt(sc, "Employee ID");
        Employee existing = payroll.findEmployee(id);
        if (existing == null) {
            System.out.println("Employee not found.");
            return;
        }

        System.out.print("Remove " + existing + "? (y/n): ");
        String confirm = sc.nextLine().trim();
        if (!confirm.equalsIgnoreCase("y")) {
            System.out.println("Cancelled.");
            return;
        }

        if (payroll.removeEmployee(id)) {
            System.out.println("Employee removed.");
        } else {
            System.out.println("Unable to remove employee.");
        }
    }

    private static void calculateSalary(Scanner sc, PayrollManager payroll, AttendanceManager attendance) {
        int id = readInt(sc, "Employee ID");
        Employee e = payroll.findEmployee(id);
        if (e == null) {
            System.out.println("Employee not found.");
            return;
        }
        int hours = attendance.getHours(id);
        double gross = payroll.calculateGrossPay(id);
        double tax = payroll.calculateTax(id);
        double net = payroll.calculateSalary(id);

        System.out.printf("%nSalary breakdown for %s:%n", e.getName());
        System.out.printf("  Hours worked : %d%n", hours);
        System.out.printf("  Gross pay    : %.2f%n", gross);
        System.out.printf("  Tax (10%%)    : %.2f%n", tax);
        System.out.printf("  Net salary   : %.2f%n", net);
    }

    private static int readInt(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            try {
                return Integer.parseInt(sc.nextLine().trim());
            } catch (NumberFormatException ex) {
                System.out.println("Please enter a valid integer.");
            }
        }
    }

    private static double readDouble(Scanner sc, String prompt) {
        while (true) {
            System.out.print(prompt + ": ");
            try {
                return Double.parseDouble(sc.nextLine().trim());
            } catch (NumberFormatException ex) {
                System.out.println("Please enter a valid number.");
            }
        }
    }
}

// ==================== EMPLOYEE HIERARCHY (OOP) ====================

abstract class Employee {
    private static final AtomicInteger ID_GEN = new AtomicInteger(1000);

    private final int id;
    private String name;
    private double bonus;
    private double deductions;

    protected Employee(String name) {
        this(ID_GEN.getAndIncrement(), name, 0.0, 0.0);
    }

    protected Employee(int id, String name, double bonus, double deductions) {
        this.id = id;
        this.name = name;
        this.bonus = bonus;
        this.deductions = deductions;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public double getBonus() { return bonus; }
    public void setBonus(double bonus) { this.bonus = bonus; }
    public void addBonus(double amount) { this.bonus += amount; }
    public double getDeductions() { return deductions; }
    public void setDeductions(double deductions) { this.deductions = deductions; }
    public void addDeduction(double amount) { this.deductions += amount; }

    public abstract double calculateGrossPay(int hoursWorked);
    public abstract String getEmployeeType();

    @Override
    public String toString() {
        return String.format("%d - %s (%s)", id, name, getEmployeeType());
    }
}

class FullTimeEmployee extends Employee {
    private double monthlySalary;

    FullTimeEmployee(String name, double monthlySalary) {
        super(name);
        this.monthlySalary = monthlySalary;
    }

    FullTimeEmployee(int id, String name, double monthlySalary, double bonus, double deductions) {
        super(id, name, bonus, deductions);
        this.monthlySalary = monthlySalary;
    }

    double getMonthlySalary() { return monthlySalary; }

    @Override
    public double calculateGrossPay(int hoursWorked) {
        double hourlyEquivalent = monthlySalary / 160.0;
        int overtimeHours = Math.max(0, hoursWorked - 160);
        double overtimePay = overtimeHours * hourlyEquivalent * 1.5;
        return monthlySalary + overtimePay + getBonus() - getDeductions();
    }

    @Override
    public String getEmployeeType() {
        return "Full-Time";
    }
}

class PartTimeEmployee extends Employee {
    private double hourlyRate;

    PartTimeEmployee(String name, double hourlyRate) {
        super(name);
        this.hourlyRate = hourlyRate;
    }

    PartTimeEmployee(int id, String name, double hourlyRate, double bonus, double deductions) {
        super(id, name, bonus, deductions);
        this.hourlyRate = hourlyRate;
    }

    double getHourlyRate() { return hourlyRate; }

    @Override
    public double calculateGrossPay(int hoursWorked) {
        return (hoursWorked * hourlyRate) + getBonus() - getDeductions();
    }

    @Override
    public String getEmployeeType() {
        return "Part-Time";
    }
}

// ==================== ATTENDANCE (HashMap) ====================

class AttendanceManager {
    private final HashMap<Integer, Integer> hoursWorked = new HashMap<>();

    void recordHours(int employeeId, int hours) {
        hoursWorked.put(employeeId, hoursWorked.getOrDefault(employeeId, 0) + hours);
    }

    int getHours(int employeeId) {
        return hoursWorked.getOrDefault(employeeId, 0);
    }

    void resetHours(int employeeId) {
        hoursWorked.remove(employeeId);
    }
}

// ==================== PAYROLL MANAGER (ArrayList + HashMap) ====================

class PayrollManager {
    private final List<Employee> employees = new ArrayList<>();
    private final HashMap<Integer, Employee> index = new HashMap<>();
    private final AttendanceManager attendanceManager;
    private double taxRate = 0.10;

    PayrollManager(AttendanceManager attendanceManager) {
        this.attendanceManager = attendanceManager;
    }

    void addEmployee(Employee e) {
        employees.add(e);
        index.put(e.getId(), e);
    }

    Employee findEmployee(int id) {
        return index.get(id);
    }

    List<Employee> getAllEmployees() {
        return new ArrayList<>(employees);
    }

    boolean removeEmployee(int id) {
        Employee employee = index.remove(id);
        if (employee == null) {
            return false;
        }
        employees.removeIf(emp -> emp.getId() == id);
        attendanceManager.resetHours(id);
        return true;
    }

    boolean updateEmployee(int id, String name, String type, double payAmount, double bonus, double deductions) {
        Employee existing = findEmployee(id);
        if (existing == null || name == null || name.isBlank()) {
            return false;
        }

        String normalizedType = type == null ? "" : type.trim().toLowerCase();
        Employee updated;
        if ("full-time".equals(normalizedType) || "fulltime".equals(normalizedType)) {
            updated = new FullTimeEmployee(id, name.trim(), payAmount, bonus, deductions);
        } else if ("part-time".equals(normalizedType) || "parttime".equals(normalizedType)) {
            updated = new PartTimeEmployee(id, name.trim(), payAmount, bonus, deductions);
        } else {
            return false;
        }

        for (int i = 0; i < employees.size(); i++) {
            if (employees.get(i).getId() == id) {
                employees.set(i, updated);
                break;
            }
        }
        index.put(id, updated);
        return true;
    }

    boolean addBonus(int id, double amount) {
        Employee e = findEmployee(id);
        if (e == null) return false;
        e.addBonus(amount);
        return true;
    }

    boolean addDeduction(int id, double amount) {
        Employee e = findEmployee(id);
        if (e == null) return false;
        e.addDeduction(amount);
        return true;
    }

    double calculateGrossPay(int id) {
        Employee e = findEmployee(id);
        if (e == null) return Double.NaN;
        return e.calculateGrossPay(attendanceManager.getHours(id));
    }

    double calculateTax(int id) {
        double gross = calculateGrossPay(id);
        if (Double.isNaN(gross)) return Double.NaN;
        return Math.max(0, gross) * taxRate;
    }

    double calculateSalary(int id) {
        double gross = calculateGrossPay(id);
        if (Double.isNaN(gross)) return Double.NaN;
        return gross - calculateTax(id);
    }

    String generateReport() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-8s %-20s %-12s %-8s %-10s %-10s %-10s%n",
                "EmpID", "Name", "Type", "Hours", "Gross", "Tax", "Net"));
        sb.append("-".repeat(82)).append("\n");

        for (Employee e : employees) {
            int hours = attendanceManager.getHours(e.getId());
            double gross = e.calculateGrossPay(hours);
            double tax = Math.max(0, gross) * taxRate;
            double net = gross - tax;
            sb.append(String.format("%-8d %-20s %-12s %-8d %-10.2f %-10.2f %-10.2f%n",
                    e.getId(), e.getName(), e.getEmployeeType(), hours, gross, tax, net));
        }
        return sb.toString();
    }
}

// ==================== PAYROLL SERVICE ====================

class PayrollService {
    private static final PayrollService INSTANCE = new PayrollService();

    private final AttendanceManager attendanceManager = new AttendanceManager();
    private final PayrollManager payrollManager = new PayrollManager(attendanceManager);

    private PayrollService() {}

    static PayrollService getInstance() {
        return INSTANCE;
    }

    AttendanceManager getAttendanceManager() {
        return attendanceManager;
    }

    PayrollManager getPayrollManager() {
        return payrollManager;
    }

    List<Map<String, Object>> getEmployeeSummaries() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Employee employee : payrollManager.getAllEmployees()) {
            rows.add(toEmployeeMap(employee));
        }
        return rows;
    }

    Map<String, Object> toEmployeeMap(Employee employee) {
        Map<String, Object> row = new LinkedHashMap<>();
        int id = employee.getId();
        row.put("id", id);
        row.put("name", employee.getName());
        row.put("type", employee.getEmployeeType());
        row.put("hours", attendanceManager.getHours(id));
        row.put("bonus", employee.getBonus());
        row.put("deductions", employee.getDeductions());

        if (employee instanceof FullTimeEmployee fullTime) {
            row.put("monthlySalary", fullTime.getMonthlySalary());
        } else if (employee instanceof PartTimeEmployee partTime) {
            row.put("hourlyRate", partTime.getHourlyRate());
        }

        return row;
    }

    Map<String, Object> getSalaryBreakdown(int id) {
        Employee employee = payrollManager.findEmployee(id);
        if (employee == null) {
            return null;
        }

        Map<String, Object> breakdown = new LinkedHashMap<>();
        breakdown.put("id", id);
        breakdown.put("name", employee.getName());
        breakdown.put("type", employee.getEmployeeType());
        breakdown.put("hours", attendanceManager.getHours(id));
        breakdown.put("bonus", employee.getBonus());
        breakdown.put("deductions", employee.getDeductions());
        breakdown.put("gross", payrollManager.calculateGrossPay(id));
        breakdown.put("tax", payrollManager.calculateTax(id));
        breakdown.put("net", payrollManager.calculateSalary(id));
        return breakdown;
    }

    Map<String, Object> getEmployeeSummary(int id) {
        Employee employee = payrollManager.findEmployee(id);
        return employee == null ? null : toEmployeeMap(employee);
    }

    boolean removeEmployee(int id) {
        return payrollManager.removeEmployee(id);
    }

    Employee updateEmployee(int id, String name, String type, double payAmount, double bonus, double deductions) {
        if (!payrollManager.updateEmployee(id, name, type, payAmount, bonus, deductions)) {
            return null;
        }
        return payrollManager.findEmployee(id);
    }

    List<Map<String, Object>> getReportRows() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Employee employee : payrollManager.getAllEmployees()) {
            Map<String, Object> breakdown = getSalaryBreakdown(employee.getId());
            if (breakdown != null) {
                rows.add(breakdown);
            }
        }
        return rows;
    }
}

// ==================== JSON UTIL ====================

final class JsonUtil {
    private JsonUtil() {}

    static String toJson(Object value) {
        if (value == null) return "null";
        if (value instanceof String s) return "\"" + escape(s) + "\"";
        if (value instanceof Number || value instanceof Boolean) return String.valueOf(value);
        if (value instanceof Map<?, ?> map) {
            StringBuilder sb = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                if (!first) sb.append(",");
                first = false;
                sb.append(toJson(String.valueOf(entry.getKey()))).append(":").append(toJson(entry.getValue()));
            }
            sb.append("}");
            return sb.toString();
        }
        if (value instanceof List<?> list) {
            StringBuilder sb = new StringBuilder("[");
            boolean first = true;
            for (Object item : list) {
                if (!first) sb.append(",");
                first = false;
                sb.append(toJson(item));
            }
            sb.append("]");
            return sb.toString();
        }
        return toJson(String.valueOf(value));
    }

    static Map<String, String> parseObject(String json) {
        Map<String, String> result = new LinkedHashMap<>();
        String body = json == null ? "" : json.trim();
        if (!body.startsWith("{") || !body.endsWith("}")) {
            return result;
        }
        body = body.substring(1, body.length() - 1).trim();
        if (body.isEmpty()) {
            return result;
        }

        for (String pair : splitTopLevel(body)) {
            int colon = pair.indexOf(':');
            if (colon < 0) continue;
            String key = unquote(pair.substring(0, colon).trim());
            String value = pair.substring(colon + 1).trim();
            result.put(key, unquote(value));
        }
        return result;
    }

    private static List<String> splitTopLevel(String body) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inString = false;
        for (int i = 0; i < body.length(); i++) {
            char ch = body.charAt(i);
            if (ch == '"' && (i == 0 || body.charAt(i - 1) != '\\')) {
                inString = !inString;
            }
            if (ch == ',' && !inString) {
                parts.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        if (!current.isEmpty()) {
            parts.add(current.toString().trim());
        }
        return parts;
    }

    private static String unquote(String value) {
        String trimmed = value.trim();
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            return unescape(trimmed.substring(1, trimmed.length() - 1));
        }
        return trimmed;
    }

    private static String escape(String value) {
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private static String unescape(String value) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '\\' && i + 1 < value.length()) {
                char next = value.charAt(++i);
                switch (next) {
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    default -> sb.append(next);
                }
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }
}

// ==================== WEB SERVER + REST API ====================

class PayrollServer {
    private static final Path FRONTEND_DIR = Paths.get("frontend").toAbsolutePath().normalize();
    private final PayrollService service = PayrollService.getInstance();

    void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/employees", new EmployeesHandler());
        server.createContext("/api/attendance", new AttendanceHandler());
        server.createContext("/api/bonus", new BonusHandler());
        server.createContext("/api/deduction", new DeductionHandler());
        server.createContext("/api/salary", new SalaryHandler());
        server.createContext("/api/report", new ReportHandler());
        server.createContext("/", new StaticFileHandler());
        server.setExecutor(null);
        server.start();

        System.out.println("Payroll web server running at http://localhost:" + port);
        System.out.println("Open the URL in your browser to use the frontend.");
        System.out.println("For console mode run: java PayrollApp cli");
    }

    private void sendJson(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = JsonUtil.toJson(body).getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=utf-8");
        headers.set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendError(HttpExchange exchange, int status, String message) throws IOException {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("error", message);
        sendJson(exchange, status, error);
    }

    private String readBody(HttpExchange exchange) throws IOException {
        try (InputStream in = exchange.getRequestBody()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private Map<String, String> readJsonBody(HttpExchange exchange) throws IOException {
        return JsonUtil.parseObject(readBody(exchange));
    }

    private class EmployeesHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            String method = exchange.getRequestMethod();
            Integer employeeId = extractTrailingId(exchange.getRequestURI().getPath());

            if ("GET".equalsIgnoreCase(method)) {
                if (employeeId == null) {
                    sendJson(exchange, 200, service.getEmployeeSummaries());
                    return;
                }
                Map<String, Object> employee = service.getEmployeeSummary(employeeId);
                if (employee == null) {
                    sendError(exchange, 404, "Employee not found.");
                    return;
                }
                sendJson(exchange, 200, employee);
                return;
            }

            if ("POST".equalsIgnoreCase(method)) {
                if (employeeId != null) {
                    sendError(exchange, 405, "Method not allowed.");
                    return;
                }
                Employee employee = createEmployeeFromBody(readJsonBody(exchange), exchange);
                if (employee == null) return;
                service.getPayrollManager().addEmployee(employee);
                sendJson(exchange, 201, service.toEmployeeMap(employee));
                return;
            }

            if ("PUT".equalsIgnoreCase(method)) {
                if (employeeId == null) {
                    sendError(exchange, 400, "Employee ID is required.");
                    return;
                }
                Map<String, String> body = readJsonBody(exchange);
                String name = body.getOrDefault("name", "").trim();
                String type = body.getOrDefault("type", "").trim().toLowerCase();

                if (name.isEmpty()) {
                    sendError(exchange, 400, "Name is required.");
                    return;
                }

                try {
                    double payAmount;
                    if ("full-time".equals(type) || "fulltime".equals(type)) {
                        String salaryText = body.get("monthlySalary");
                        if (salaryText == null || salaryText.isBlank()) {
                            sendError(exchange, 400, "Monthly salary is required.");
                            return;
                        }
                        payAmount = Double.parseDouble(salaryText);
                    } else if ("part-time".equals(type) || "parttime".equals(type)) {
                        String rateText = body.get("hourlyRate");
                        if (rateText == null || rateText.isBlank()) {
                            sendError(exchange, 400, "Hourly rate is required.");
                            return;
                        }
                        payAmount = Double.parseDouble(rateText);
                    } else {
                        sendError(exchange, 400, "Type must be full-time or part-time.");
                        return;
                    }

                    if (payAmount < 0) {
                        sendError(exchange, 400, "Pay amount cannot be negative.");
                        return;
                    }

                    double bonus = parseOptionalDouble(body.get("bonus"), 0);
                    double deductions = parseOptionalDouble(body.get("deductions"), 0);
                    if (bonus < 0 || deductions < 0) {
                        sendError(exchange, 400, "Bonus and deductions cannot be negative.");
                        return;
                    }

                    Employee updated = service.updateEmployee(employeeId, name, type, payAmount, bonus, deductions);
                    if (updated == null) {
                        sendError(exchange, 404, "Employee not found.");
                        return;
                    }
                    sendJson(exchange, 200, service.toEmployeeMap(updated));
                } catch (NumberFormatException ex) {
                    sendError(exchange, 400, "Invalid number in request.");
                }
                return;
            }

            if ("DELETE".equalsIgnoreCase(method)) {
                if (employeeId == null) {
                    sendError(exchange, 400, "Employee ID is required.");
                    return;
                }
                if (!service.removeEmployee(employeeId)) {
                    sendError(exchange, 404, "Employee not found.");
                    return;
                }
                Map<String, Object> response = new LinkedHashMap<>();
                response.put("message", "Employee removed.");
                response.put("id", employeeId);
                sendJson(exchange, 200, response);
                return;
            }

            sendError(exchange, 405, "Method not allowed.");
        }
    }

    private Employee createEmployeeFromBody(Map<String, String> body, HttpExchange exchange) throws IOException {
        String name = body.getOrDefault("name", "").trim();
        String type = body.getOrDefault("type", "").trim().toLowerCase();

        if (name.isEmpty()) {
            sendError(exchange, 400, "Name is required.");
            return null;
        }

        try {
            if ("full-time".equals(type) || "fulltime".equals(type)) {
                String salaryText = body.get("monthlySalary");
                if (salaryText == null || salaryText.isBlank()) {
                    sendError(exchange, 400, "Monthly salary is required.");
                    return null;
                }
                double salary = Double.parseDouble(salaryText);
                if (salary < 0) {
                    sendError(exchange, 400, "Monthly salary cannot be negative.");
                    return null;
                }
                return new FullTimeEmployee(name, salary);
            }
            if ("part-time".equals(type) || "parttime".equals(type)) {
                String rateText = body.get("hourlyRate");
                if (rateText == null || rateText.isBlank()) {
                    sendError(exchange, 400, "Hourly rate is required.");
                    return null;
                }
                double rate = Double.parseDouble(rateText);
                if (rate < 0) {
                    sendError(exchange, 400, "Hourly rate cannot be negative.");
                    return null;
                }
                return new PartTimeEmployee(name, rate);
            }
            sendError(exchange, 400, "Type must be full-time or part-time.");
            return null;
        } catch (NumberFormatException ex) {
            sendError(exchange, 400, "Invalid salary or hourly rate.");
            return null;
        }
    }

    private static Integer extractTrailingId(String path) {
        String idPart = path.substring(path.lastIndexOf('/') + 1);
        if ("employees".equals(idPart)) {
            return null;
        }
        try {
            return Integer.parseInt(idPart);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static double parseOptionalDouble(String value, double defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return Double.parseDouble(value);
    }

    private class AttendanceHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendError(exchange, 405, "Method not allowed.");
                return;
            }

            Map<String, String> body = readJsonBody(exchange);
            try {
                int employeeId = Integer.parseInt(body.get("employeeId"));
                int hours = Integer.parseInt(body.get("hours"));
                if (hours < 0) {
                    sendError(exchange, 400, "Hours cannot be negative.");
                    return;
                }
                if (service.getPayrollManager().findEmployee(employeeId) == null) {
                    sendError(exchange, 404, "Employee not found.");
                    return;
                }
                service.getAttendanceManager().recordHours(employeeId, hours);
                Map<String, Object> response = new LinkedHashMap<>();
                response.put("employeeId", employeeId);
                response.put("hours", service.getAttendanceManager().getHours(employeeId));
                sendJson(exchange, 200, response);
            } catch (NumberFormatException ex) {
                sendError(exchange, 400, "Invalid employee ID or hours.");
            }
        }
    }

    private class BonusHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            handleAmountUpdate(exchange, true);
        }
    }

    private class DeductionHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            handleAmountUpdate(exchange, false);
        }
    }

    private void handleAmountUpdate(HttpExchange exchange, boolean bonus) throws IOException {
        addCors(exchange);
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            exchange.sendResponseHeaders(204, -1);
            return;
        }
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendError(exchange, 405, "Method not allowed.");
            return;
        }

        Map<String, String> body = readJsonBody(exchange);
        try {
            int employeeId = Integer.parseInt(body.get("employeeId"));
            double amount = Double.parseDouble(body.get("amount"));
            PayrollManager payroll = service.getPayrollManager();
            boolean ok = bonus ? payroll.addBonus(employeeId, amount) : payroll.addDeduction(employeeId, amount);
            if (!ok) {
                sendError(exchange, 404, "Employee not found.");
                return;
            }
            sendJson(exchange, 200, service.toEmployeeMap(payroll.findEmployee(employeeId)));
        } catch (NumberFormatException ex) {
            sendError(exchange, 400, "Invalid employee ID or amount.");
        }
    }

    private class SalaryHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendError(exchange, 405, "Method not allowed.");
                return;
            }

            String path = exchange.getRequestURI().getPath();
            String idPart = path.substring(path.lastIndexOf('/') + 1);
            try {
                int id = Integer.parseInt(idPart);
                Map<String, Object> breakdown = service.getSalaryBreakdown(id);
                if (breakdown == null) {
                    sendError(exchange, 404, "Employee not found.");
                    return;
                }
                sendJson(exchange, 200, breakdown);
            } catch (NumberFormatException ex) {
                sendError(exchange, 400, "Invalid employee ID.");
            }
        }
    }

    private class ReportHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCors(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendError(exchange, 405, "Method not allowed.");
                return;
            }
            List<Map<String, Object>> rows = service.getReportRows();
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("rows", rows);
            sendJson(exchange, 200, response);
        }
    }

    private class StaticFileHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                addCors(exchange);
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                sendError(exchange, 405, "Method not allowed.");
                return;
            }

            String requestPath = exchange.getRequestURI().getPath();
            if ("/".equals(requestPath)) {
                requestPath = "/index.html";
            }

            Path filePath = FRONTEND_DIR.resolve(requestPath.substring(1)).toAbsolutePath().normalize();
            if (!filePath.startsWith(FRONTEND_DIR) || !Files.exists(filePath) || Files.isDirectory(filePath)) {
                sendError(exchange, 404, "File not found.");
                return;
            }

            String contentType = contentTypeFor(filePath);
            byte[] bytes = Files.readAllBytes(filePath);
            Headers headers = exchange.getResponseHeaders();
            headers.set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    private static void addCors(HttpExchange exchange) {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type");
    }

    private static String contentTypeFor(Path filePath) {
        String name = filePath.getFileName().toString().toLowerCase();
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".css")) return "text/css; charset=utf-8";
        if (name.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) return "image/jpeg";
        if (name.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }
}

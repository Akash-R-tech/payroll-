# Employee Payroll Management System

All Java code is in **one file**: `PayrollApp.java`

The frontend files stay in the `frontend/` folder (HTML, CSS, JS).

## Run the Web App (with frontend)

```powershell
cd c:\Users\LENOVO\employe
javac PayrollApp.java
java PayrollApp
```

Open [http://localhost:8080](http://localhost:8080) in your browser.

Custom port:

```powershell
java PayrollApp 9090
```

## Run the Console App

```powershell
javac PayrollApp.java
java PayrollApp cli
```

## What's inside PayrollApp.java

| Section | Classes |
|---------|---------|
| Employee Management | `Employee`, `FullTimeEmployee`, `PartTimeEmployee` |
| Attendance | `AttendanceManager` (HashMap) |
| Salary & Reports | `PayrollManager` (ArrayList + HashMap) |
| Shared Logic | `PayrollService` |
| Web API | `PayrollServer` |
| JSON Helper | `JsonUtil` |
| Entry Point | `PayrollApp` (console + web) |

## DSA & OOP

- **ArrayList** — employee storage
- **HashMap** — employee lookup and attendance tracking
- **OOP hierarchy** — abstract `Employee` with full-time and part-time subclasses

## Frontend Features

- Add, edit, and remove employees
- Record attendance
- Add bonus and deductions
- Calculate salary
- Generate payroll report

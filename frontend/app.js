const API_BASE = (() => {
  const { protocol, port } = window.location;
  if (protocol === "file:" || (port && port !== "8080")) {
    return "http://localhost:8080/api";
  }
  return "/api";
})();

const panelTitles = {
  dashboard: ["Dashboard", "Overview of employees and payroll activity"],
  employees: ["Employees", "Add and manage employee records"],
  attendance: ["Attendance", "Track working hours for payroll"],
  adjustments: ["Bonus & Deductions", "Apply bonuses and deductions"],
  salary: ["Salary Calculator", "View gross pay, tax, and net salary"],
  report: ["Payroll Report", "Generate management payroll summary"],
};

let employees = [];

const els = {
  panelTitle: document.getElementById("panel-title"),
  panelSubtitle: document.getElementById("panel-subtitle"),
  serverWarning: document.getElementById("server-warning"),
  toast: document.getElementById("toast"),
  statEmployees: document.getElementById("stat-employees"),
  statHours: document.getElementById("stat-hours"),
  statNet: document.getElementById("stat-net"),
  dashboardTableBody: document.getElementById("dashboard-table-body"),
  employeesTableBody: document.getElementById("employees-table-body"),
  reportTableBody: document.getElementById("report-table-body"),
  salaryResult: document.getElementById("salary-result"),
  empType: document.getElementById("emp-type"),
  monthlySalaryField: document.getElementById("monthly-salary-field"),
  hourlyRateField: document.getElementById("hourly-rate-field"),
  empSalary: document.getElementById("emp-salary"),
  empRate: document.getElementById("emp-rate"),
  editModal: document.getElementById("edit-modal"),
  editEmpId: document.getElementById("edit-emp-id"),
  editEmpName: document.getElementById("edit-emp-name"),
  editEmpType: document.getElementById("edit-emp-type"),
  editMonthlySalaryField: document.getElementById("edit-monthly-salary-field"),
  editHourlyRateField: document.getElementById("edit-hourly-rate-field"),
  editEmpSalary: document.getElementById("edit-emp-salary"),
  editEmpRate: document.getElementById("edit-emp-rate"),
  editEmpBonus: document.getElementById("edit-emp-bonus"),
  editEmpDeductions: document.getElementById("edit-emp-deductions"),
};

function formatMoney(value) {
  return `₹${Number(value || 0).toFixed(2)}`;
}

function showToast(message, type = "success") {
  els.toast.textContent = message;
  els.toast.className = `toast ${type}`;
  setTimeout(() => {
    els.toast.className = "toast hidden";
  }, 3000);
}

function setServerWarning(visible) {
  els.serverWarning.classList.toggle("hidden", !visible);
}

async function api(path, options = {}) {
  let response;
  try {
    response = await fetch(`${API_BASE}${path}`, {
      headers: { "Content-Type": "application/json" },
      ...options,
    });
  } catch (error) {
    setServerWarning(true);
    throw new Error("Cannot connect to server. Run: java PayrollApp");
  }

  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    throw new Error(data.error || "Request failed");
  }
  setServerWarning(false);
  return data;
}

function payInfo(employee) {
  if (employee.type === "Full-Time") {
    return formatMoney(employee.monthlySalary) + " / month";
  }
  return formatMoney(employee.hourlyRate) + " / hour";
}

function renderEmployeeOptions() {
  const selects = [
    "attendance-employee",
    "bonus-employee",
    "deduction-employee",
    "salary-employee",
  ].map((id) => document.getElementById(id));

  const options = employees.length
    ? employees
        .map((emp) => `<option value="${emp.id}">${emp.id} - ${emp.name}</option>`)
        .join("")
    : `<option value="">No employees available</option>`;

  selects.forEach((select) => {
    select.innerHTML = options;
    select.disabled = employees.length === 0;
  });
}

function employeeTypeToApi(type) {
  return type === "Full-Time" ? "full-time" : "part-time";
}

function renderEmployeesTable() {
  if (!employees.length) {
    els.employeesTableBody.innerHTML =
      `<tr><td colspan="6" class="empty">No employees yet</td></tr>`;
    return;
  }

  els.employeesTableBody.innerHTML = employees
    .map(
      (emp) => `
      <tr>
        <td>${emp.id}</td>
        <td>${emp.name}</td>
        <td><span class="badge">${emp.type}</span></td>
        <td>${payInfo(emp)}</td>
        <td>${emp.hours}</td>
        <td>
          <div class="actions">
            <button type="button" class="btn btn-secondary btn-small" data-edit-id="${emp.id}">Edit</button>
            <button type="button" class="btn btn-danger btn-small" data-delete-id="${emp.id}">Delete</button>
          </div>
        </td>
      </tr>`
    )
    .join("");
}

function renderDashboard() {
  els.statEmployees.textContent = employees.length;
  els.statHours.textContent = employees.reduce((sum, emp) => sum + emp.hours, 0);

  if (!employees.length) {
    els.statNet.textContent = formatMoney(0);
    els.dashboardTableBody.innerHTML =
      `<tr><td colspan="6" class="empty">No employees yet</td></tr>`;
    return;
  }

  Promise.all(employees.map((emp) => api(`/salary/${emp.id}`)))
    .then((rows) => {
      const totalNet = rows.reduce((sum, row) => sum + row.net, 0);
      els.statNet.textContent = formatMoney(totalNet);
    })
    .catch(() => {
      els.statNet.textContent = formatMoney(0);
    });

  els.dashboardTableBody.innerHTML = employees
    .map(
      (emp) => `
      <tr>
        <td>${emp.id}</td>
        <td>${emp.name}</td>
        <td>${emp.type}</td>
        <td>${emp.hours}</td>
        <td>${formatMoney(emp.bonus)}</td>
        <td>${formatMoney(emp.deductions)}</td>
      </tr>`
    )
    .join("");
}

async function loadEmployees() {
  employees = await api("/employees");
  renderEmployeeOptions();
  renderEmployeesTable();
  renderDashboard();
}

function renderSalaryResult(data) {
  els.salaryResult.className = "salary-result";
  els.salaryResult.innerHTML = `
    <div class="salary-row"><span>Employee</span><strong>${data.name}</strong></div>
    <div class="salary-row"><span>Type</span><strong>${data.type}</strong></div>
    <div class="salary-row"><span>Hours Worked</span><strong>${data.hours}</strong></div>
    <div class="salary-row"><span>Bonus</span><strong>${formatMoney(data.bonus)}</strong></div>
    <div class="salary-row"><span>Deductions</span><strong>${formatMoney(data.deductions)}</strong></div>
    <div class="salary-row"><span>Gross Pay</span><strong>${formatMoney(data.gross)}</strong></div>
    <div class="salary-row"><span>Tax (10%)</span><strong>${formatMoney(data.tax)}</strong></div>
    <div class="salary-row"><span>Net Salary</span><strong>${formatMoney(data.net)}</strong></div>
  `;
}

function renderReport(rows) {
  if (!rows.length) {
    els.reportTableBody.innerHTML =
      `<tr><td colspan="7" class="empty">No payroll data available</td></tr>`;
    return;
  }

  els.reportTableBody.innerHTML = rows
    .map(
      (row) => `
      <tr>
        <td>${row.id}</td>
        <td>${row.name}</td>
        <td>${row.type}</td>
        <td>${row.hours}</td>
        <td>${formatMoney(row.gross)}</td>
        <td>${formatMoney(row.tax)}</td>
        <td>${formatMoney(row.net)}</td>
      </tr>`
    )
    .join("");
}

function switchPanel(panelId) {
  document.querySelectorAll(".panel").forEach((panel) => {
    panel.classList.toggle("active", panel.id === panelId);
  });
  document.querySelectorAll(".nav-btn").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.panel === panelId);
  });

  const [title, subtitle] = panelTitles[panelId];
  els.panelTitle.textContent = title;
  els.panelSubtitle.textContent = subtitle;
}

function toggleTypeFields(typeSelect, salaryField, rateField, salaryInput, rateInput) {
  const isFullTime = typeSelect.value === "full-time";
  salaryField.classList.toggle("hidden", !isFullTime);
  rateField.classList.toggle("hidden", isFullTime);
  salaryInput.disabled = !isFullTime;
  rateInput.disabled = isFullTime;
  salaryInput.required = isFullTime;
  rateInput.required = !isFullTime;
}

function toggleEmployeeTypeFields() {
  toggleTypeFields(
    els.empType,
    els.monthlySalaryField,
    els.hourlyRateField,
    els.empSalary,
    els.empRate
  );
}

function toggleEditEmployeeTypeFields() {
  toggleTypeFields(
    els.editEmpType,
    els.editMonthlySalaryField,
    els.editHourlyRateField,
    els.editEmpSalary,
    els.editEmpRate
  );
}

function validateEmployeeForm(type, nameInput, salaryInput, rateInput) {
  const name = nameInput.value.trim();
  if (!name) {
    throw new Error("Please enter the employee name.");
  }

  if (type === "full-time") {
    const salary = salaryInput.value.trim();
    if (!salary || Number(salary) < 0) {
      throw new Error("Please enter a valid monthly salary.");
    }
  } else {
    const rate = rateInput.value.trim();
    if (!rate || Number(rate) < 0) {
      throw new Error("Please enter a valid hourly rate.");
    }
  }
}

function openEditModal(employee) {
  els.editEmpId.value = employee.id;
  els.editEmpName.value = employee.name;
  els.editEmpType.value = employeeTypeToApi(employee.type);
  els.editEmpSalary.value = employee.monthlySalary ?? "";
  els.editEmpRate.value = employee.hourlyRate ?? "";
  els.editEmpBonus.value = employee.bonus ?? 0;
  els.editEmpDeductions.value = employee.deductions ?? 0;
  toggleEditEmployeeTypeFields();
  els.editModal.classList.remove("hidden");
}

function closeEditModal() {
  els.editModal.classList.add("hidden");
}

async function deleteEmployee(id) {
  const employee = employees.find((emp) => emp.id === id);
  const label = employee ? `${employee.name} (${id})` : `ID ${id}`;
  if (!window.confirm(`Remove employee ${label}? This cannot be undone.`)) {
    return;
  }

  await api(`/employees/${id}`, { method: "DELETE" });
  await loadEmployees();
  showToast("Employee removed");
}

document.querySelectorAll(".nav-btn").forEach((btn) => {
  btn.addEventListener("click", () => switchPanel(btn.dataset.panel));
});

document.getElementById("refresh-btn").addEventListener("click", async () => {
  try {
    await loadEmployees();
    showToast("Data refreshed");
  } catch (error) {
    showToast(error.message, "error");
  }
});

els.empType.addEventListener("change", toggleEmployeeTypeFields);
els.editEmpType.addEventListener("change", toggleEditEmployeeTypeFields);

els.employeesTableBody.addEventListener("click", async (event) => {
  const editId = event.target.dataset.editId;
  const deleteId = event.target.dataset.deleteId;

  if (editId) {
    const employee = employees.find((emp) => String(emp.id) === editId);
    if (employee) {
      openEditModal(employee);
    }
    return;
  }

  if (deleteId) {
    try {
      await deleteEmployee(Number(deleteId));
    } catch (error) {
      showToast(error.message, "error");
    }
  }
});

document.querySelectorAll("[data-close-modal]").forEach((element) => {
  element.addEventListener("click", closeEditModal);
});

document.getElementById("add-employee-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const type = els.empType.value;

  try {
    validateEmployeeForm(type, document.getElementById("emp-name"), els.empSalary, els.empRate);

    const payload = {
      name: document.getElementById("emp-name").value.trim(),
      type,
    };

    if (type === "full-time") {
      payload.monthlySalary = document.getElementById("emp-salary").value.trim();
    } else {
      payload.hourlyRate = document.getElementById("emp-rate").value.trim();
    }

    await api("/employees", {
      method: "POST",
      body: JSON.stringify(payload),
    });
    event.target.reset();
    toggleEmployeeTypeFields();
    await loadEmployees();
    showToast("Employee added successfully");
  } catch (error) {
    showToast(error.message, "error");
  }
});

document.getElementById("edit-employee-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const type = els.editEmpType.value;
  const id = els.editEmpId.value;

  try {
    validateEmployeeForm(type, els.editEmpName, els.editEmpSalary, els.editEmpRate);

    const payload = {
      name: els.editEmpName.value.trim(),
      type,
      bonus: els.editEmpBonus.value.trim() || "0",
      deductions: els.editEmpDeductions.value.trim() || "0",
    };

    if (type === "full-time") {
      payload.monthlySalary = els.editEmpSalary.value.trim();
    } else {
      payload.hourlyRate = els.editEmpRate.value.trim();
    }

    await api(`/employees/${id}`, {
      method: "PUT",
      body: JSON.stringify(payload),
    });
    closeEditModal();
    await loadEmployees();
    showToast("Employee updated successfully");
  } catch (error) {
    showToast(error.message, "error");
  }
});

document.getElementById("attendance-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  try {
    await api("/attendance", {
      method: "POST",
      body: JSON.stringify({
        employeeId: document.getElementById("attendance-employee").value,
        hours: document.getElementById("attendance-hours").value,
      }),
    });
    event.target.reset();
    await loadEmployees();
    showToast("Attendance recorded");
  } catch (error) {
    showToast(error.message, "error");
  }
});

document.getElementById("bonus-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  try {
    await api("/bonus", {
      method: "POST",
      body: JSON.stringify({
        employeeId: document.getElementById("bonus-employee").value,
        amount: document.getElementById("bonus-amount").value,
      }),
    });
    event.target.reset();
    await loadEmployees();
    showToast("Bonus added");
  } catch (error) {
    showToast(error.message, "error");
  }
});

document.getElementById("deduction-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  try {
    await api("/deduction", {
      method: "POST",
      body: JSON.stringify({
        employeeId: document.getElementById("deduction-employee").value,
        amount: document.getElementById("deduction-amount").value,
      }),
    });
    event.target.reset();
    await loadEmployees();
    showToast("Deduction added");
  } catch (error) {
    showToast(error.message, "error");
  }
});

document.getElementById("salary-form").addEventListener("submit", async (event) => {
  event.preventDefault();
  const employeeId = document.getElementById("salary-employee").value;
  try {
    const data = await api(`/salary/${employeeId}`);
    renderSalaryResult(data);
  } catch (error) {
    showToast(error.message, "error");
  }
});

document.getElementById("generate-report-btn").addEventListener("click", async () => {
  try {
    const data = await api("/report");
    renderReport(data.rows || []);
    showToast("Report generated");
  } catch (error) {
    showToast(error.message, "error");
  }
});

toggleEmployeeTypeFields();
loadEmployees().catch((error) => showToast(error.message, "error"));

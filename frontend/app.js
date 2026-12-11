const API_BASE = window.FRONTEND_API_BASE || "http://localhost:8080";
const SESSION_KEY = "online-courses-session";
const state = {
    session: loadSession(),
    courses: [],
    teacherCourses: [],
    users: [],
    studentEnrollments: [],
    studentPayments: [],
    certificates: [],
    learning: null
};

const $ = (selector) => document.querySelector(selector);
const $$ = (selector) => Array.from(document.querySelectorAll(selector));

function loadSession() {
    try { return JSON.parse(localStorage.getItem(SESSION_KEY)) || null; } catch (_) { return null; }
}

function saveSession(session) {
    state.session = session;
    localStorage.setItem(SESSION_KEY, JSON.stringify(session));
}

function clearSession() {
    state.session = null;
    localStorage.removeItem(SESSION_KEY);
}

function roles() { return state.session?.roles || []; }
function hasRole(role) { return roles().includes(role); }
function authHeaders() { return state.session?.accessToken ? { Authorization: `Bearer ${state.session.accessToken}` } : {}; }

async function api(path, options = {}) {
    const headers = { Accept: "application/json", ...authHeaders(), ...(options.headers || {}) };
    if (options.body && !headers["Content-Type"]) headers["Content-Type"] = "application/json";
    const response = await fetch(`${API_BASE}${path}`, { ...options, headers });
    const text = await response.text();
    let data = null;
    if (text) {
        try { data = JSON.parse(text); } catch (_) { data = text; }
    }
    if (!response.ok) {
        const message = data?.detail || data?.message || data?.title || (typeof data === "string" ? data : `Request failed (${response.status})`);
        throw new Error(message);
    }
    return data;
}

function showToast(message, error = false) {
    const toast = $("#toast");
    toast.textContent = message;
    toast.className = `toast show${error ? " error" : ""}`;
    window.clearTimeout(showToast.timer);
    showToast.timer = window.setTimeout(() => { toast.className = "toast"; }, 4200);
}

function escapeHtml(value) {
    return String(value ?? "").replace(/[&<>'"]/g, (character) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", "'": "&#39;", '"': "&quot;" }[character]));
}

function formatDate(value) { return value ? new Date(value).toLocaleString() : ""; }
function formObject(form) { return Object.fromEntries(new FormData(form).entries()); }

function updateView() {
    const authenticated = Boolean(state.session?.accessToken);
    $("#authView").hidden = authenticated;
    $("#dashboardView").hidden = !authenticated;
    $("#sessionArea").hidden = !authenticated;
    $("#studentNav").hidden = !authenticated || !hasRole("STUDENT");
    if (!authenticated) {
        $("#catalogPanel").hidden = false;
        $("#studentRoutePage").hidden = true;
        return;
    }
    $("#userBadge").textContent = `${state.session.username} · ${roles().join(", ")}`;
    $("#welcomeTitle").textContent = `Welcome, ${state.session.username}`;
    $("#studentPanel").hidden = !hasRole("STUDENT");
    $("#teacherPanel").hidden = !hasRole("TEACHER");
    $("#adminPanel").hidden = !hasRole("ADMIN");
    if (!hasRole("STUDENT")) {
        $("#catalogPanel").hidden = false;
        $("#studentRoutePage").hidden = true;
    }
}

async function login(form) {
    const values = formObject(form);
    const response = await api("/api/v1/auth/login", { method: "POST", body: JSON.stringify(values) });
    saveSession(response);
    updateView();
    await loadDashboard();
    showToast("Logged in successfully");
}

async function register(form) {
    await api("/api/v1/auth/register", { method: "POST", body: JSON.stringify(formObject(form)) });
    $("#loginForm [name=username]").value = form.elements.username.value;
    $("#loginForm [name=password]").value = form.elements.password.value;
    activateAuthTab("login");
    showToast("Account created. You can log in now.");
}

async function loadDashboard() {
    await loadCourses();
    const jobs = [];
    if (hasRole("STUDENT")) jobs.push(loadStudentData());
    if (hasRole("TEACHER")) jobs.push(loadTeacherData());
    if (hasRole("ADMIN")) jobs.push(loadAdminData());
    await Promise.all(jobs);
}

function setStudentPage(page) {
    if (!hasRole("STUDENT")) return;
    const home = page === "home";
    $("#catalogPanel").hidden = !home;
    $("#studentPanel").hidden = !home;
    $("#studentRoutePage").hidden = home;
    if (home) {
        window.history.pushState({}, "", "#/");
    } else {
        window.history.pushState({}, "", `#/${page}`);
    }
}

function showStudentHome() {
    setStudentPage("home");
}

async function loadCourses() {
    const query = $("#catalogQuery").value.trim();
    const params = new URLSearchParams({ page: "0", size: "50" });
    if (query) params.set("q", query);
    const result = await api(`/api/v1/courses?${params}`);
    state.courses = result.items || [];
    $("#courseGrid").innerHTML = state.courses.length ? state.courses.map(courseCard).join("") : '<p class="empty">No published courses found.</p>';
}

function courseCard(course) {
    const canEnroll = hasRole("STUDENT") && course.status === "PUBLISHED" && course.freeSeats > 0;
    return `<article class="course-card">
        <span class="badge ${course.status === "PUBLISHED" ? "success" : ""}">${escapeHtml(course.status)}</span>
        <h3>${escapeHtml(course.title)}</h3>
        <p>${escapeHtml(course.description || "No description")}</p>
        <p><strong>${escapeHtml(course.price)} ${escapeHtml(course.currency || "KZT")}</strong> · ${course.freeSeats} of ${course.capacity} seats free</p>
        <small class="muted">${course.lessonCount || 0} lessons</small>
        <div class="card-actions">
            <button class="button button-secondary" data-action="view-course" data-id="${course.id}">View details</button>
            ${canEnroll ? `<button class="button button-primary" data-action="open-enroll" data-id="${course.id}" data-title="${escapeHtml(course.title)}">Enroll</button>` : ""}
        </div>
    </article>`;
}

async function showCourse(courseId) {
    const [course, lessons] = await Promise.all([api(`/api/v1/courses/${courseId}`), api(`/api/v1/courses/${courseId}/lessons`)]);
    $("#courseDialogContent").innerHTML = `<p class="eyebrow">COURSE DETAILS</p><h2>${escapeHtml(course.title)}</h2>
        <p>${escapeHtml(course.description || "No description")}</p>
        <p><strong>${escapeHtml(course.price)} ${escapeHtml(course.currency || "KZT")}</strong> · ${course.freeSeats} seats available</p>
        <h3>Lessons</h3>${lessons.length ? `<div class="stack-list">${lessons.map((lesson) => `<div class="list-card"><div><strong>${lesson.position}. ${escapeHtml(lesson.title)}</strong><small>${lesson.durationMinutes} minutes · ${escapeHtml(lesson.content)}</small></div></div>`).join("")}</div>` : '<p class="empty">No lessons published yet.</p>'}`;
    $("#courseDialog").showModal();
}

async function loadStudentData() {
    const [enrollments, payments] = await Promise.all([
        api("/api/v1/enrollments/my?page=0&size=50&sort=id,desc"),
        api("/api/v1/payments/my?page=0&size=50&sort=createdAt,desc")
    ]);
    const enrollmentItems = enrollments.content || [];
    state.studentEnrollments = enrollmentItems;
    state.studentPayments = payments.items || [];
    const paymentByEnrollment = new Map((payments.items || []).map((payment) => [payment.enrollmentId, payment]));
    $("#enrollmentList").innerHTML = enrollmentItems.length ? enrollmentItems.map((item) => {
        const payment = paymentByEnrollment.get(item.id);
        const paymentStatus = enrollmentPaymentStatus(item, payment);
        const payButton = item.status === "PENDING" && payment?.status !== "COMPLETED" ? `<button class="button button-primary" data-action="pay-enrollment" data-id="${item.id}">Pay now</button>` : "";
        const lessonsButton = ["CONFIRMED", "COMPLETED"].includes(item.status) ? `<button class="button button-secondary" data-action="open-lessons" data-id="${item.id}">Open lessons</button>` : "";
        return `<div class="list-card"><div><strong>${escapeHtml(item.courseTitle)}</strong><small>${escapeHtml(item.status)} · ${escapeHtml(item.price)} ${escapeHtml(item.currency || "KZT")}</small><small class="payment-status">Payment: ${escapeHtml(paymentStatus)}</small></div><div class="card-actions">${payButton}${lessonsButton}${["PENDING", "CONFIRMED"].includes(item.status) ? `<button class="button button-danger" data-action="cancel-enrollment" data-id="${item.id}">Cancel</button>` : ""}<button class="button button-secondary" data-action="history" data-id="${item.id}">History</button></div></div>`;
    }).join("") : '<p class="empty">No enrollments yet.</p>';
    $("#studentPaymentList").innerHTML = payments.items?.length ? payments.items.map(paymentCard).join("") : '<p class="empty">No payments yet.</p>';
}

function enrollmentPaymentStatus(enrollment, payment) {
    if (payment?.status === "COMPLETED") return "COMPLETED — paid";
    if (payment?.status === "FAILED") return "FAILED — declined";
    if (payment?.status === "REFUNDED") return "REFUNDED";
    if (payment?.status === "CANCELLED") return "CANCELLED";
    if (enrollment.status === "PENDING" && !payment) return "PENDING PAYMENT";
    if (payment?.status === "PENDING" || enrollment.status === "PENDING") return "PROCESSING";
    return "NOT CREATED";
}

function paymentCard(payment, admin = false) {
    const canRefund = admin && payment.status === "COMPLETED";
    return `<div class="list-card"><div><strong>${escapeHtml(payment.status)} · ${escapeHtml(payment.amount)} ${escapeHtml(payment.currency || "KZT")}</strong><small>${escapeHtml(payment.paymentMethod || "")} · ${formatDate(payment.createdAt)}</small></div><div class="card-actions"><button class="button button-secondary" data-action="attempts" data-id="${payment.id}">Attempts</button>${canRefund ? `<button class="button button-danger" data-action="refund" data-id="${payment.id}">Refund</button>` : ""}</div></div>`;
}

async function loadTeacherData() {
    const result = await api("/api/v1/courses/mine?page=0&size=50&sort=createdAt,desc");
    state.teacherCourses = result.items || [];
    $("#teacherCourses").innerHTML = state.teacherCourses.length ? state.teacherCourses.map((course) => `<article class="course-card"><span class="badge ${course.status === "PUBLISHED" ? "success" : ""}">${escapeHtml(course.status)}</span><h3>${escapeHtml(course.title)}</h3><p>${escapeHtml(course.price)} ${escapeHtml(course.currency || "KZT")} · ${course.lessonCount || 0} lessons · ${course.capacity} seats</p><div class="card-actions"><button class="button button-secondary" data-action="edit-course" data-id="${course.id}">Edit</button><button class="button button-secondary" data-action="add-lesson" data-id="${course.id}">Add lesson</button>${course.status === "DRAFT" ? `<button class="button button-primary" data-action="publish-course" data-id="${course.id}">Publish</button>` : ""}</div></article>`).join("") : '<p class="empty">Create your first course above.</p>';
    await loadTeacherEnrollments();
}

async function loadTeacherEnrollments() {
    const status = new FormData($("#teacherEnrollmentForm")).get("status");
    const params = new URLSearchParams({ page: "0", size: "50", sort: "id,desc" });
    if (status) params.set("status", status);
    const result = await api(`/api/v1/enrollments?${params}`);
    $("#teacherEnrollments").innerHTML = result.content?.length ? result.content.map((item) => enrollmentCard(item, true)).join("") : '<p class="empty">No enrollments match the filter.</p>';
}

function enrollmentCard(item, showStudent = false) {
    const canComplete = item.status === "CONFIRMED";
    const student = showStudent ? `<small>Student ID: ${escapeHtml(item.studentId || "Unavailable")}</small>` : "";
    return `<div class="list-card"><div><strong>${escapeHtml(item.courseTitle)}</strong>${student}<small>${escapeHtml(item.status)} · ${escapeHtml(item.price)} ${escapeHtml(item.currency || "KZT")}</small></div><div class="card-actions">${canComplete ? `<button class="button button-primary" data-action="complete-enrollment" data-id="${item.id}">Mark completed</button>` : ""}</div></div>`;
}

async function loadAdminData() {
    await Promise.all([loadAdminPayments(), loadAdminEnrollments(), loadUsers()]);
}

async function loadAdminPayments() {
    const status = new FormData($("#adminPaymentForm")).get("status");
    const params = new URLSearchParams({ page: "0", size: "50" });
    if (status) params.set("status", status);
    const result = await api(`/api/v1/payments?${params}`);
    $("#adminPayments").innerHTML = result.items?.length ? result.items.map((item) => paymentCard(item, true)).join("") : '<p class="empty">No payments match the filter.</p>';
}

async function loadAdminEnrollments() {
    const status = new FormData($("#adminEnrollmentForm")).get("status");
    const params = new URLSearchParams({ page: "0", size: "50", sort: "id,desc" });
    if (status) params.set("status", status);
    const result = await api(`/api/v1/enrollments?${params}`);
    $("#adminEnrollments").innerHTML = result.content?.length ? result.content.map(enrollmentCard).join("") : '<p class="empty">No enrollments match the filter.</p>';
}

async function loadUsers() {
    state.users = await api("/api/v1/users");
    $("#userList").innerHTML = state.users.length ? state.users.map((user) => `<div class="list-card"><div><strong>${escapeHtml(user.username)}</strong><small>${escapeHtml(user.email)} · ${escapeHtml((user.roles || []).join(", "))}</small></div><button class="button button-secondary" data-action="edit-roles" data-id="${user.id}">Edit roles</button></div>`).join("") : '<p class="empty">No users found.</p>';
}

async function createCourse(form) {
    const values = formObject(form);
    const courseId = values.courseId;
    delete values.courseId;
    values.price = Number(values.price);
    values.capacity = Number(values.capacity);
    await api(courseId ? `/api/v1/courses/${courseId}` : "/api/v1/courses", { method: courseId ? "PUT" : "POST", body: JSON.stringify(values) });
    form.reset();
    form.elements.currency.value = "KZT";
    $("#courseSubmitButton").textContent = "Create draft course";
    await loadTeacherData();
    await loadCourses();
    showToast(courseId ? "Course updated" : "Draft course created");
}

function editCourse(courseId) {
    const course = state.teacherCourses.find((item) => item.id === courseId);
    if (!course) return;
    const form = $("#courseForm");
    form.elements.courseId.value = course.id;
    form.elements.title.value = course.title || "";
    form.elements.description.value = course.description || "";
    form.elements.price.value = course.price || "";
    form.elements.currency.value = course.currency || "KZT";
    form.elements.capacity.value = course.capacity || 1;
    $("#courseSubmitButton").textContent = "Save course changes";
    form.scrollIntoView({ behavior: "smooth", block: "center" });
}

async function addLesson(form) {
    const values = formObject(form);
    const courseId = values.courseId;
    delete values.courseId;
    values.position = Number(values.position);
    values.durationMinutes = Number(values.durationMinutes);
    await api(`/api/v1/courses/${courseId}/lessons`, { method: "POST", body: JSON.stringify(values) });
    $("#lessonDialog").close();
    await loadTeacherData();
    showToast("Lesson added");
}

async function enroll(form) {
    const values = formObject(form);
    const response = await api("/api/v1/enrollments", { method: "POST", body: JSON.stringify({ courseId: values.courseId, paymentMethod: "pm_pending" }) });
    $("#enrollDialog").close();
    await loadStudentData();
    showToast("Enrollment created. Choose a payment result to continue.");
    await openPaymentPage(response.id);
}

function currentEnrollment(id) {
    return state.studentEnrollments.find((item) => item.id === id);
}

async function openPaymentPage(enrollmentId) {
    const enrollment = currentEnrollment(enrollmentId) || await api(`/api/v1/enrollments/${enrollmentId}`);
    setStudentPage("payment");
    $("#studentRouteContent").innerHTML = `<div class="route-toolbar"><div><p class="eyebrow">PAYMENT</p><h2>Complete payment</h2><p class="muted">${escapeHtml(enrollment.courseTitle)} · ${escapeHtml(enrollment.price)} ${escapeHtml(enrollment.currency || "KZT")}</p></div><button class="button button-secondary" data-action="student-home">Back to my learning</button></div>
        <div class="payment-choice-grid"><button class="payment-choice payment-choice-success" data-action="pay-choice" data-id="${enrollment.id}" data-method="pm_test_ok"><strong>Pay successfully</strong><span>Simulate an approved payment</span></button><button class="payment-choice payment-choice-danger" data-action="pay-choice" data-id="${enrollment.id}" data-method="pm_test_declined"><strong>Payment declined</strong><span>Simulate a declined payment</span></button></div>`;
}

async function payEnrollment(enrollmentId, paymentMethod) {
    await api(`/api/v1/enrollments/${enrollmentId}/pay`, { method: "POST", body: JSON.stringify({ paymentMethod }) });
    showStudentHome();
    await loadStudentData();
    showToast(paymentMethod === "pm_test_ok" ? "Payment submitted. Waiting for confirmation..." : "Payment declined. Updating enrollment status...");
    for (let attempt = 0; attempt < 5; attempt += 1) {
        await new Promise((resolve) => window.setTimeout(resolve, 500));
        if (!state.session?.accessToken) return;
        await loadStudentData();
    }
}

async function openLearningPage(enrollmentId) {
    const enrollment = currentEnrollment(enrollmentId) || await api(`/api/v1/enrollments/${enrollmentId}`);
    const [lessons, progress] = await Promise.all([
        api(`/api/v1/courses/${enrollment.courseId}/lessons`),
        api(`/api/v1/enrollments/${enrollmentId}/progress`)
    ]);
    state.learning = { enrollment, lessons, progress: new Set((progress || []).map((item) => item.lessonId)), selectedLessonId: null };
    setStudentPage("learning");
    renderLearningPage();
}

function renderLearningPage() {
    const learning = state.learning;
    if (!learning) return;
    const completed = learning.lessons.filter((lesson) => learning.progress.has(lesson.id)).length;
    const allComplete = learning.lessons.length > 0 && completed === learning.lessons.length;
    const selected = learning.lessons.find((lesson) => lesson.id === learning.selectedLessonId);
    $("#studentRouteContent").innerHTML = `<div class="route-toolbar"><div><p class="eyebrow">MY LEARNING</p><h2>${escapeHtml(learning.enrollment.courseTitle)}</h2><p class="muted">${completed} of ${learning.lessons.length} lessons completed</p></div><button class="button button-secondary" data-action="student-home">Back to my learning</button></div>
        <div class="lesson-layout"><div class="lesson-list">${learning.lessons.length ? learning.lessons.map((lesson) => { const done = learning.progress.has(lesson.id); return `<button class="lesson-item${done ? " completed" : ""}" data-action="open-lesson" data-enrollment-id="${learning.enrollment.id}" data-lesson-id="${lesson.id}"><span><strong>${lesson.position}. ${escapeHtml(lesson.title)}</strong><small>${lesson.durationMinutes} minutes</small></span><span>${done ? "Completed" : "Open"}</span></button>`; }).join("") : '<p class="empty">No lessons are available yet.</p>'}</div><div class="lesson-preview">${selected ? `<p class="eyebrow">LESSON ${selected.position}</p><h3>${escapeHtml(selected.title)}</h3><p>${escapeHtml(selected.content)}</p>` : '<p class="muted">Select a lesson to start learning.</p>'}</div></div>
        ${allComplete ? `<div class="certificate-callout"><div><strong>All lessons completed</strong><p class="muted">Your certificate is ready to issue.</p></div><button class="button button-primary" data-action="get-certificate" data-id="${learning.enrollment.id}">Get a certificate</button></div>` : ""}`;
}

function openLesson(enrollmentId, lessonId) {
    const learning = state.learning;
    if (!learning || learning.enrollment.id !== enrollmentId) return;
    const lesson = learning.lessons.find((item) => item.id === lessonId);
    if (!lesson) return;
    learning.selectedLessonId = lessonId;
    const complete = learning.progress.has(lessonId);
    $("#studentRouteContent").innerHTML = `<div class="route-toolbar"><div><p class="eyebrow">LESSON ${lesson.position}</p><h2>${escapeHtml(lesson.title)}</h2><p class="muted">${lesson.durationMinutes} minutes · ${escapeHtml(learning.enrollment.courseTitle)}</p></div><button class="button button-secondary" data-action="open-lessons" data-id="${enrollmentId}">Back to lessons</button></div><article class="lesson-content"><p>${escapeHtml(lesson.content)}</p><div class="card-actions">${complete ? '<span class="badge success">Lesson completed</span>' : `<button class="button button-primary" data-action="complete-lesson" data-enrollment-id="${enrollmentId}" data-lesson-id="${lessonId}">Mark lesson completed</button>`}</div></article>`;
    setStudentPage("lesson");
}

async function completeLesson(enrollmentId, lessonId) {
    await api(`/api/v1/enrollments/${enrollmentId}/progress/${lessonId}/complete`, { method: "POST" });
    await openLearningPage(enrollmentId);
    showToast("Lesson marked as completed");
}

async function getCertificate(enrollmentId) {
    await api(`/api/v1/enrollments/${enrollmentId}/certificate`, { method: "POST" });
    showToast("Certificate issued");
    await showCertificates();
}

async function showCertificates() {
    state.certificates = await api("/api/v1/enrollments/certificates");
    setStudentPage("certificates");
    $("#studentRouteContent").innerHTML = `<div class="route-toolbar"><div><p class="eyebrow">ACHIEVEMENTS</p><h2>My certificates</h2><p class="muted">Certificates issued for courses you completed.</p></div><button class="button button-secondary" data-action="student-home">Back to my learning</button></div>${state.certificates.length ? `<div class="certificate-grid">${state.certificates.map((certificate) => `<article class="certificate-card"><span class="badge success">CERTIFICATE</span><h3>${escapeHtml(certificate.courseTitle)}</h3><p>Issued ${formatDate(certificate.issuedAt)}</p><small class="muted">ID: ${escapeHtml(certificate.id)}</small></article>`).join("")}</div>` : '<p class="empty">No certificates yet. Complete every lesson in an enrolled course to earn one.</p>'}`;
}

async function cancelEnrollment(id) {
    await api(`/api/v1/enrollments/${id}/cancel`, { method: "POST" });
    await loadStudentData();
    showToast("Enrollment cancellation requested");
}

async function showHistory(id) {
    const history = await api(`/api/v1/enrollments/${id}/history`);
    $("#courseDialogContent").innerHTML = `<p class="eyebrow">ENROLLMENT HISTORY</p><h2>State changes</h2><div class="stack-list">${history.map((entry) => `<div class="list-card"><div><strong>${escapeHtml(entry.status)}</strong><small>${escapeHtml(entry.cancelReason || entry.source || "")} · ${formatDate(entry.occurredAt)}</small></div></div>`).join("")}</div>`;
    $("#courseDialog").showModal();
}

async function refundPayment(id) {
    const reason = window.prompt("Refund reason", "ADMIN_REFUND");
    if (!reason) return;
    await api(`/api/v1/payments/${id}/refund`, { method: "POST", body: JSON.stringify({ reason }) });
    await loadAdminPayments();
    showToast("Payment refunded");
}

async function showAttempts(id) {
    const attempts = await api(`/api/v1/payments/${id}/attempts`);
    $("#courseDialogContent").innerHTML = `<p class="eyebrow">PAYMENT ATTEMPTS</p><h2>Charge history</h2><div class="stack-list">${attempts.length ? attempts.map((attempt) => `<div class="list-card"><div><strong>Attempt ${attempt.attemptNo}: ${escapeHtml(attempt.outcome)}</strong><small>${escapeHtml(attempt.errorCode || "No error")} · ${formatDate(attempt.createdAt)}</small></div></div>`).join("") : '<p class="empty">No attempts recorded.</p>'}</div>`;
    $("#courseDialog").showModal();
}

async function completeEnrollment(id) {
    await api(`/api/v1/enrollments/${id}/complete`, { method: "POST" });
    await loadAdminEnrollments();
    showToast("Enrollment completed");
}

async function updateRoles(form) {
    const roles = $$(`#rolesForm input[name=role]:checked`).map((input) => input.value);
    if (!roles.length) { showToast("Select at least one role", true); return; }
    await api(`/api/v1/users/${form.elements.userId.value}/roles`, { method: "PATCH", body: JSON.stringify({ roles }) });
    $("#rolesDialog").close();
    await loadUsers();
    showToast("Roles updated");
}

function openRolesDialog(userId) {
    const user = state.users.find((item) => item.id === userId);
    if (!user) return;
    const form = $("#rolesForm");
    form.elements.userId.value = user.id;
    $$(`#rolesForm input[name=role]`).forEach((input) => { input.checked = (user.roles || []).includes(input.value); });
    $("#rolesDialog").showModal();
}

function activateAuthTab(tab) {
    $$('[data-auth-tab]').forEach((button) => button.classList.toggle("active", button.dataset.authTab === tab));
    $("#loginForm").hidden = tab !== "login";
    $("#registerForm").hidden = tab !== "register";
}

document.addEventListener("click", async (event) => {
    const authTab = event.target.closest("[data-auth-tab]");
    if (authTab) { activateAuthTab(authTab.dataset.authTab); return; }
    const closeButton = event.target.closest("[data-close-dialog]");
    if (closeButton) { $("#" + closeButton.dataset.closeDialog).close(); return; }
    const button = event.target.closest("[data-action]");
    if (!button) return;
    try {
        const action = button.dataset.action;
        if (action === "view-course") await showCourse(button.dataset.id);
        if (action === "open-enroll") { $("#enrollCourseTitle").textContent = button.dataset.title; $("#enrollForm").elements.courseId.value = button.dataset.id; $("#enrollDialog").showModal(); }
        if (action === "cancel-enrollment") await cancelEnrollment(button.dataset.id);
        if (action === "history") await showHistory(button.dataset.id);
        if (action === "attempts") await showAttempts(button.dataset.id);
        if (action === "edit-course") editCourse(button.dataset.id);
        if (action === "add-lesson") { $("#lessonForm").reset(); $("#lessonForm").elements.courseId.value = button.dataset.id; $("#lessonDialog").showModal(); }
        if (action === "publish-course") { await api(`/api/v1/courses/${button.dataset.id}/publish`, { method: "POST" }); await loadTeacherData(); await loadCourses(); showToast("Course published"); }
        if (action === "refund") await refundPayment(button.dataset.id);
        if (action === "complete-enrollment") await completeEnrollment(button.dataset.id);
        if (action === "edit-roles") openRolesDialog(button.dataset.id);
        if (action === "student-home") showStudentHome();
        if (action === "certificates") await showCertificates();
        if (action === "pay-enrollment") await openPaymentPage(button.dataset.id);
        if (action === "pay-choice") await payEnrollment(button.dataset.id, button.dataset.method);
        if (action === "open-lessons") await openLearningPage(button.dataset.id);
        if (action === "open-lesson") openLesson(button.dataset.enrollmentId, button.dataset.lessonId);
        if (action === "complete-lesson") await completeLesson(button.dataset.enrollmentId, button.dataset.lessonId);
        if (action === "get-certificate") await getCertificate(button.dataset.id);
    } catch (error) { showToast(error.message, true); }
});

$("#loginForm").addEventListener("submit", async (event) => { event.preventDefault(); try { await login(event.target); } catch (error) { showToast(error.message, true); } });
$("#registerForm").addEventListener("submit", async (event) => { event.preventDefault(); try { await register(event.target); } catch (error) { showToast(error.message, true); } });
$("#catalogSearchForm").addEventListener("submit", async (event) => { event.preventDefault(); try { await loadCourses(); } catch (error) { showToast(error.message, true); } });
$("#courseForm").addEventListener("submit", async (event) => { event.preventDefault(); try { await createCourse(event.target); } catch (error) { showToast(error.message, true); } });
$("#lessonForm").addEventListener("submit", async (event) => { event.preventDefault(); try { await addLesson(event.target); } catch (error) { showToast(error.message, true); } });
$("#enrollForm").addEventListener("submit", async (event) => { event.preventDefault(); try { await enroll(event.target); } catch (error) { showToast(error.message, true); } });
$("#adminPaymentForm").addEventListener("submit", async (event) => { event.preventDefault(); try { await loadAdminPayments(); } catch (error) { showToast(error.message, true); } });
$("#adminEnrollmentForm").addEventListener("submit", async (event) => { event.preventDefault(); try { await loadAdminEnrollments(); } catch (error) { showToast(error.message, true); } });
$("#teacherEnrollmentForm").addEventListener("submit", async (event) => { event.preventDefault(); try { await loadTeacherEnrollments(); } catch (error) { showToast(error.message, true); } });
$("#rolesForm").addEventListener("submit", async (event) => { event.preventDefault(); try { await updateRoles(event.target); } catch (error) { showToast(error.message, true); } });
$("#refreshButton").addEventListener("click", async () => { try { await loadDashboard(); showToast("Data refreshed"); } catch (error) { showToast(error.message, true); } });
$("#logoutButton").addEventListener("click", () => { clearSession(); window.history.pushState({}, "", "#/"); updateView(); showToast("Logged out"); });

window.addEventListener("popstate", () => {
    if (state.session?.accessToken && hasRole("STUDENT")) showStudentHome();
});

updateView();
if (state.session?.accessToken) loadDashboard().catch((error) => showToast(error.message, true));

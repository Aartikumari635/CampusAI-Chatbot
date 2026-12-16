
/* =========================================================
   CAMPUSAI - COMPLETE FRONTEND JAVASCRIPT
   Java HttpServer + Gemini AI + MySQL
   Student Authentication + Admin Dashboard
   Chat History + Clickable Links + PDF Assistant
========================================================= */

"use strict";

/* ================= API CONFIGURATION ================= */

const API_URL = "/api/chat";
const AUTH_API = "/api/student";
const ADMIN_API = "/api/admin";

const PDF_UPLOAD_API = "/api/pdf/upload";
const PDF_ASK_API = "/api/pdf/ask";
const PDF_REMOVE_API = "/api/pdf/remove";

const STORAGE_KEY = "campusAI_premium_chats";
const SESSION_KEY = "campusAI_student_session";
const TOKEN_KEY = "campusAI_student_token";
const ADMIN_TOKEN_KEY = "campusAI_admin_token";

/* ================= GLOBAL VARIABLES ================= */

let studentToken = sessionStorage.getItem(TOKEN_KEY) || "";
let adminToken = sessionStorage.getItem(ADMIN_TOKEN_KEY) || "";

let studentSession = null;
let chats = [];

try {
    studentSession = JSON.parse(
        sessionStorage.getItem(SESSION_KEY) || "null"
    );
} catch (error) {
    studentSession = null;
}

try {
    chats = JSON.parse(
        localStorage.getItem(STORAGE_KEY) || "[]"
    );

    if (!Array.isArray(chats)) {
        chats = [];
    }
} catch (error) {
    chats = [];
}


let currentChatId = null;
let isSending = false;
let authMode = "login";

// Chat Search
let chatSearchQuery = "";

/* ================= HELPER FUNCTIONS ================= */

function getElement(id) {
    return document.getElementById(id);
}

function escapeHTML(value) {
    return String(value ?? "").replace(/[&<>"']/g, character => ({
        "&": "&amp;",
        "<": "&lt;",
        ">": "&gt;",
        '"': "&quot;",
        "'": "&#039;"
    })[character]);
}

function saveChats() {
    try {
        localStorage.setItem(
            STORAGE_KEY,
            JSON.stringify(chats)
        );
    } catch (error) {
        console.error("Unable to save chats:", error);
    }
}

function showMessage(element, message, type = "error") {
    if (!element) return;

    element.textContent = message;

    element.style.color =
        type === "success" ? "#16a34a" : "#dc2626";
}

function formatDate(value) {
    if (!value) return "N/A";

    const date = new Date(value);

    if (Number.isNaN(date.getTime())) {
        return String(value);
    }

    return date.toLocaleString();
}

function getErrorMessage(data, fallback) {
    return data?.message ||
           data?.error ||
           data?.response ||
           fallback;
}

/* ================= API HELPER ================= */

async function requestAPI(url, options = {}) {
    const headers = {
        ...(options.body ? {
            "Content-Type": "application/json"
        } : {}),
        ...(options.headers || {})
    };

    const response = await fetch(url, {
        ...options,
        headers
    });

    const responseText = await response.text();

    let data = {};

    try {
        data = responseText
            ? JSON.parse(responseText)
            : {};
    } catch (error) {
        throw new Error(
            "Server returned an invalid response."
        );
    }

    if (!response.ok || data.success === false) {
        throw new Error(
            getErrorMessage(
                data,
                "Request failed (HTTP " + response.status + ")"
            )
        );
    }

    return data;
}

async function studentRequest(endpoint, options = {}) {
    const headers = {
        ...(options.headers || {})
    };

    if (studentToken && !headers.Authorization) {
        headers.Authorization = "Bearer " + studentToken;
    }

    return requestAPI(
        AUTH_API + "/" + endpoint,
        {
            ...options,
            headers
        }
    );
}

async function adminRequest(endpoint, options = {}) {
    const headers = {
        ...(options.headers || {})
    };

    if (adminToken) {
        headers.Authorization = "Bearer " + adminToken;
    }

    return requestAPI(
        ADMIN_API + "/" + endpoint,
        {
            ...options,
            headers
        }
    );
}

/* ================= VALIDATION ================= */

function isValidEmail(email) {
    const pattern =
        /^[A-Z0-9](?:[A-Z0-9._%+-]*[A-Z0-9])?@[A-Z0-9](?:[A-Z0-9-]*[A-Z0-9])?(?:\.[A-Z]{2,})+$/i;

    return pattern.test(email);
}

function isValidFullName(name) {
    const pattern =
        /^[\p{L}\p{M}]+(?:[ .'-][\p{L}\p{M}]+)*$/u;

    return pattern.test(name.trim());
}

function validatePassword(password) {
    return (
        password.length >= 8 &&
        /[A-Z]/.test(password) &&
        /[a-z]/.test(password) &&
        /[0-9]/.test(password) &&
        /[^A-Za-z0-9]/.test(password)
    );
}

/* ================= STUDENT PROFILE ================= */

function saveStudentSession(user) {
    studentSession = {
        name: user.name || user.full_name || "Student",
        email: user.email || ""
    };

    sessionStorage.setItem(
        SESSION_KEY,
        JSON.stringify(studentSession)
    );

    updateProfile();
}

function updateProfile() {
    const nameElement = getElement("profileName");
    const emailElement = getElement("profileEmail");
    const avatar = document.querySelector(".profile .avatar");

    if (!studentSession) {
        if (nameElement) {
            nameElement.textContent = "Guest User";
        }

        if (emailElement) {
            emailElement.textContent = "Login to continue";
        }

        if (avatar) {
            avatar.textContent = "G";
        }

        return;
    }

    if (nameElement) {
        nameElement.textContent = studentSession.name;
    }

    if (emailElement) {
        emailElement.textContent = studentSession.email;
    }

    if (avatar) {
        avatar.textContent =
            studentSession.name.charAt(0).toUpperCase();
    }
}

function openProfile() {
    openAuthModal();
}

/* ================= AUTH MODAL ================= */

function createAuthModal() {
    if (getElement("campusAuthModal")) return;

    const modal = document.createElement("div");
    modal.id = "campusAuthModal";

    modal.innerHTML = `
        <div class="campus-auth-overlay"
             onclick="closeAuthModal()">

            <div class="campus-auth-card"
                 onclick="event.stopPropagation()">

                <button class="campus-auth-close"
                        onclick="closeAuthModal()">×</button>

                <h2 id="authHeading">Welcome to CampusAI</h2>

                <p id="authSubheading">
                    Sign in to your student account
                </p>

                <div id="authForm">

                    <div id="authNameGroup" style="display:none;">
                        <label>Full Name</label>
                        <input id="authName"
                               type="text"
                               placeholder="Enter your full name">
                    </div>

                    <label>Email Address</label>
                    <input id="authEmail"
                           type="email"
                           placeholder="Enter your email">

                    <label>Password</label>
                    <input id="authPassword"
                           type="password"
                           placeholder="Enter password">

                    <div id="authConfirmGroup" style="display:none;">
                        <label>Confirm Password</label>
                        <input id="authConfirmPassword"
                               type="password"
                               placeholder="Confirm password">
                    </div>

                    <p id="authPasswordHint" style="display:none;">
                        Password must contain at least 8 characters,
                        uppercase, lowercase, number and special character.
                    </p>

                    <p id="authMessage"></p>

                    <button id="authSubmitButton"
                            onclick="submitAuth()">Login</button>

                    <p class="auth-switch">
                        <span id="authSwitchText">
                            Don't have an account?
                        </span>

                        <a href="#"
                           id="authSwitchLink"
                           onclick="switchAuthMode(event)">Register</a>
                    </p>

                </div>

                <div id="authAccount" style="display:none;">
                    <h3>Your Account</h3>
                    <p id="accountName"></p>
                    <p id="accountEmail"></p>

                    <button onclick="studentLogout()">
                        Logout
                    </button>
                </div>

            </div>
        </div>
    `;

    document.body.appendChild(modal);

    const style = document.createElement("style");

    style.textContent = `
        #campusAuthModal {
            position: fixed;
            inset: 0;
            z-index: 99999;
        }

        .campus-auth-overlay {
            background: rgba(0,0,0,.65);
            display: flex;
            align-items: center;
            justify-content: center;
            min-height: 100vh;
            padding: 20px;
        }

        .campus-auth-card {
            position: relative;
            background: white;
            color: #172033;
            padding: 30px;
            width: 100%;
            max-width: 410px;
            border-radius: 18px;
            box-shadow: 0 20px 60px rgba(0,0,0,.25);
        }

        .campus-auth-card h2 {
            margin-top: 5px;
        }

        .campus-auth-card label {
            display: block;
            margin: 15px 0 6px;
            font-size: 13px;
            font-weight: 600;
        }

        .campus-auth-card input {
            width: 100%;
            padding: 12px;
            border: 1px solid #d1d5db;
            border-radius: 9px;
            box-sizing: border-box;
        }

        .campus-auth-card button:not(.campus-auth-close) {
            width: 100%;
            padding: 12px;
            margin-top: 18px;
            border: none;
            border-radius: 9px;
            background: #2563eb;
            color: white;
            cursor: pointer;
        }

        .campus-auth-close {
            position: absolute;
            right: 15px;
            top: 12px;
            border: none;
            background: transparent;
            font-size: 26px;
            cursor: pointer;
        }

        .auth-switch {
            text-align: center;
            margin-top: 18px;
        }

        .auth-switch a {
            color: #2563eb;
            font-weight: 600;
        }
    `;

    document.head.appendChild(style);
}

function openAuthModal() {
    createAuthModal();

    const modal = getElement("campusAuthModal");

    modal.style.display = "block";

    if (studentToken && studentSession) {
        showAccountView();
    } else {
        setAuthMode("login");
    }
}

function closeAuthModal() {
    const modal = getElement("campusAuthModal");

    if (modal) {
        modal.style.display = "none";
    }
}

function setAuthMode(mode) {
    authMode = mode;

    const heading = getElement("authHeading");
    const subtitle = getElement("authSubheading");
    const nameGroup = getElement("authNameGroup");
    const confirmGroup = getElement("authConfirmGroup");
    const hint = getElement("authPasswordHint");
    const button = getElement("authSubmitButton");
    const switchText = getElement("authSwitchText");
    const switchLink = getElement("authSwitchLink");
    const message = getElement("authMessage");

    getElement("authForm").style.display = "block";
    getElement("authAccount").style.display = "none";

    nameGroup.style.display =
        mode === "register" ? "block" : "none";

    confirmGroup.style.display =
        mode === "register" ? "block" : "none";

    hint.style.display =
        mode === "register" ? "block" : "none";

    heading.textContent =
        mode === "register"
            ? "Create Student Account"
            : "Welcome to CampusAI";

    subtitle.textContent =
        mode === "register"
            ? "Register to use CampusAI"
            : "Sign in to your student account";

    button.textContent =
        mode === "register" ? "Create Account" : "Login";

    switchText.textContent =
        mode === "register"
            ? "Already have an account?"
            : "Don't have an account?";

    switchLink.textContent =
        mode === "register" ? "Login" : "Register";

    message.textContent = "";
}

function switchAuthMode(event) {
    event.preventDefault();

    setAuthMode(
        authMode === "login" ? "register" : "login"
    );
}

function showAccountView() {
    getElement("authForm").style.display = "none";
    getElement("authAccount").style.display = "block";

    getElement("accountName").textContent =
        "Name: " + (studentSession?.name || "");

    getElement("accountEmail").textContent =
        "Email: " + (studentSession?.email || "");
}

/* ================= STUDENT LOGIN / REGISTER ================= */

async function submitAuth() {
    const name = getElement("authName").value.trim();
    const email = getElement("authEmail").value.trim();
    const password = getElement("authPassword").value;

    const message = getElement("authMessage");
    const button = getElement("authSubmitButton");

    if (!isValidEmail(email)) {
        showMessage(message, "Enter a valid email address.");
        return;
    }

    if (authMode === "register") {
        const confirmPassword =
            getElement("authConfirmPassword").value;

        if (!isValidFullName(name)) {
            showMessage(message, "Enter a valid full name.");
            return;
        }

        if (!validatePassword(password)) {
            showMessage(
                message,
                "Password must contain 8 characters, uppercase, lowercase, number and special character."
            );
            return;
        }

        if (password !== confirmPassword) {
            showMessage(message, "Passwords do not match.");
            return;
        }
    }

    button.disabled = true;
    button.textContent = "Please wait...";

    try {
        const endpoint =
            authMode === "register" ? "register" : "login";

        const body =
            authMode === "register"
                ? { name, email, password }
                : { email, password };

        const data = await studentRequest(endpoint, {
            method: "POST",
            body: JSON.stringify(body)
        });

        if (!data.token) {
            throw new Error(
                "Server did not return an authentication token."
            );
        }

        studentToken = data.token;

        sessionStorage.setItem(
            TOKEN_KEY,
            studentToken
        );

        saveStudentSession({
            name: data.name ||
                  data.full_name ||
                  name ||
                  email.split("@")[0],
            email: data.email || email
        });

        closeAuthModal();

        updateProfile();

    } catch (error) {
        showMessage(message, error.message);
    } finally {
        button.disabled = false;

        button.textContent =
            authMode === "register"
                ? "Create Account"
                : "Login";
    }
}

async function studentLogout() {
    try {
        if (studentToken) {
            await studentRequest("logout", {
                method: "POST"
            });
        }
    } catch (error) {
        console.warn("Logout request:", error.message);
    }

    studentToken = "";
    studentSession = null;

    sessionStorage.removeItem(TOKEN_KEY);
    sessionStorage.removeItem(SESSION_KEY);

    updateProfile();
    closeAuthModal();

    alert("You have been logged out.");
}

/* ================= CHAT HISTORY ================= */

function createNewChat() {
    return {
        id: Date.now().toString(),
        title: "New Chat",
        messages: [],
        createdAt: new Date().toISOString()
    };
}

function newChat() {
    const chat = createNewChat();

    chats.unshift(chat);
    currentChatId = chat.id;

    saveChats();
    renderChatHistory();
    renderMessages();

    focusChat();
}

function getCurrentChat() {
    return chats.find(
        chat => chat.id === currentChatId
    );
}

function renderChatHistory() {

    const container = getElement("chatHistoryList");

    if (!container) return;

    container.innerHTML = "";

    const filteredChats = searchChats(chats);

    const countElement = getElement("chatSearchCount");

 
if (countElement) {

    if (chatSearchQuery) {

        countElement.textContent =
            filteredChats.length > 0
                ? "Found chats: " +
                  filteredChats.map(chat =>
                      chat.title || "New Chat"
                  ).join(", ")
                : "No matching chats found.";

    } else {

        countElement.textContent =
            chats.length + " chat(s)";
    }
}


    if (filteredChats.length === 0) {

        const empty = document.createElement("p");

        empty.textContent = chatSearchQuery
            ? "No matching chats found."
            : "No conversations yet.";

        empty.style.padding = "15px";
        empty.style.color = "#94a3b8";

        container.appendChild(empty);

        return;
    }

    filteredChats.forEach(chat => {

        const item = document.createElement("div");

        item.className =
            "chat-history-item" +
            (chat.id === currentChatId ? " active" : "");

        item.innerHTML = `
            <span class="chat-history-title">
                ${escapeHTML(chat.title)}
            </span>

            <button
                class="delete-chat-button"
                title="Delete chat"
            >×</button>
        `;

        item.addEventListener("click", () => {

            openChat(chat.id);

        });

        item.querySelector(".delete-chat-button")
            .addEventListener("click", event => {

                event.stopPropagation();

                deleteChat(chat.id);

            });

        container.appendChild(item);

    });
}

function openChat(id) {
    currentChatId = id;

    renderChatHistory();
    renderMessages();

    focusChat();
}

function deleteChat(id) {
    chats = chats.filter(
        chat => chat.id !== id
    );

    if (currentChatId === id) {
        currentChatId = null;

        if (chats.length > 0) {
            currentChatId = chats[0].id;
        } else {
            const chat = createNewChat();

            chats.unshift(chat);
            currentChatId = chat.id;
        }
    }

    saveChats();
    renderChatHistory();
    renderMessages();
}

function clearCurrentChat() {
    const chat = getCurrentChat();

    if (!chat) return;

    if (!confirm("Clear all messages in this chat?")) {
        return;
    }

    chat.messages = [];
    chat.title = "New Chat";

    saveChats();
    renderChatHistory();
    renderMessages();
}

/* ================= MESSAGE RENDERING ================= */

function linkifyText(text) {
    const escaped = escapeHTML(text);

    return escaped.replace(
        /(https?:\/\/[^\s<]+)/g,
        url => {
            const cleanUrl = url.replace(/[),.!?]+$/, "");
            const ending = url.slice(cleanUrl.length);

            return `<a href="${cleanUrl}"
                       target="_blank"
                       rel="noopener noreferrer">${cleanUrl}</a>${ending}`;
        }
    ).replace(/\n/g, "<br>");
}

function addMessageToUI(message, sender) {
    const container = getElement("messages");

    if (!container) return;

    const messageElement = document.createElement("div");

    messageElement.className =
        sender === "user"
            ? "message user-message"
            : "message bot-message";

    const content = document.createElement("div");

    content.className = "message-content";
    content.innerHTML = linkifyText(message);

    messageElement.appendChild(content);
    container.appendChild(messageElement);

    container.scrollTop = container.scrollHeight;
}

function renderMessages() {
    const container = getElement("messages");

    if (!container) return;

    container.innerHTML = "";

    const chat = getCurrentChat();

    if (!chat || !Array.isArray(chat.messages) ||
        chat.messages.length === 0) {

        container.innerHTML = `
            <div class="welcome-message">
                <h2>Hello! Welcome to CampusAI</h2>
                <p>How can I help you today?</p>
            </div>
        `;

        return;
    }

    chat.messages.forEach(message => {
        addMessageToUI(
            message.text,
            message.sender
        );
    });
}

function showTypingIndicator() {
    const container = getElement("messages");

    if (!container) return;

    const typing = document.createElement("div");

    typing.id = "typingIndicator";
    typing.className = "message bot-message";
    typing.textContent = "CampusAI is thinking...";

    container.appendChild(typing);
    container.scrollTop = container.scrollHeight;
}

function removeTypingIndicator() {
    const typing = getElement("typingIndicator");

    if (typing) {
        typing.remove();
    }
}

/* ================= CHAT FUNCTIONS ================= */

function focusChat() {
    const input = getElement("userInput");

    if (input) {
        input.focus();
    }

    const chatSection = getElement("chat");

    if (chatSection) {
        chatSection.scrollIntoView({
            behavior: "smooth",
            block: "start"
        });
    }
}

function askCampus(question) {
    const input = getElement("userInput");

    if (!input) return;

    input.value = question;

    focusChat();
    sendMessage();
}

async function sendMessage() {
    if (isSending) return;

    const input = getElement("userInput");

    if (!input) return;

    const message = input.value.trim();

    if (!message) return;

    if (!currentChatId) {
        const chat = createNewChat();

        chats.unshift(chat);
        currentChatId = chat.id;
    }

    const chat = getCurrentChat();

    if (!chat) return;

    isSending = true;
    input.value = "";

    chat.messages.push({
        sender: "user",
        text: message,
        createdAt: new Date().toISOString()
    });

    if (chat.title === "New Chat") {
        chat.title =
            message.length > 30
                ? message.substring(0, 30) + "..."
                : message;
    }

    saveChats();
    renderChatHistory();
    renderMessages();

    showTypingIndicator();

    const sendButton = getElement("sendBtn");

    if (sendButton) {
        sendButton.disabled = true;
    }

    try {
        const headers = {};

        if (studentToken) {
            headers.Authorization =
                "Bearer " + studentToken;
        }

        const data = await requestAPI(API_URL, {
            method: "POST",
            headers,
            body: JSON.stringify({
                message: message
            })
        });

        const answer =
            data.response ||
            data.reply ||
            data.answer;

        if (!answer) {
            throw new Error(
                "The AI returned an empty response."
            );
        }

        chat.messages.push({
            sender: "assistant",
            text: answer,
            createdAt: new Date().toISOString()
        });

    } catch (error) {
        chat.messages.push({
            sender: "assistant",
            text: "Sorry, I couldn't process your request. " +
                  error.message,
            createdAt: new Date().toISOString()
        });

    } finally {
        saveChats();

        removeTypingIndicator();
        renderMessages();

        isSending = false;

        if (sendButton) {
            sendButton.disabled = false;
        }

        input.focus();
    }
}

/* ================= NAVIGATION ================= */

function setActiveNav(element) {
    document.querySelectorAll(".sidebar a")
        .forEach(link => {
            link.classList.remove("active");
        });

    if (element) {
        element.classList.add("active");
    }
}

/* ================= ADMIN DASHBOARD ================= */

function openAdminPanel() {
    const panel = getElement("adminPanel");

    if (!panel) {
        console.error("Admin panel section not found.");
        return;
    }

    panel.hidden = false;
    panel.style.display = "block";

    if (adminToken) {
        showAdminDashboard();
        loadAdminDashboard();
    } else {
        showAdminLogin();
    }

    panel.scrollIntoView({
        behavior: "smooth",
        block: "start"
    });
}

function showAdminLogin() {
    const loginBox = getElement("adminLoginBox");
    const dashboardBox = getElement("adminDashboardBox");

    if (loginBox) loginBox.style.display = "block";
    if (dashboardBox) dashboardBox.style.display = "none";
}

function showAdminDashboard() {
    const loginBox = getElement("adminLoginBox");
    const dashboardBox = getElement("adminDashboardBox");

    if (loginBox) loginBox.style.display = "none";
    if (dashboardBox) dashboardBox.style.display = "block";
}

/* ================= ADMIN LOGIN ================= */

async function adminLogin() {
    const email = getElement("adminEmail")?.value.trim();
    const password = getElement("adminPassword")?.value;
    const message = getElement("adminLoginMessage");
    const button = getElement("adminLoginBtn");

    if (!email || !password) {
        showMessage(
            message,
            "Enter your admin email and password."
        );
        return;
    }

    if (button) {
        button.disabled = true;
        button.textContent = "Signing in...";
    }

    try {
        const data = await requestAPI(
            ADMIN_API + "/login",
            {
                method: "POST",
                body: JSON.stringify({
                    email,
                    password
                })
            }
        );

        if (!data.token) {
            throw new Error(
                "Admin token was not returned by server."
            );
        }

        adminToken = data.token;

        sessionStorage.setItem(
            ADMIN_TOKEN_KEY,
            adminToken
        );

        showAdminDashboard();

        const welcome = getElement("adminWelcome");

        if (welcome) {
            welcome.textContent =
                "Welcome, " + (data.email || email);
        }

        await loadAdminDashboard();

    } catch (error) {
        showMessage(message, error.message);
    } finally {
        if (button) {
            button.disabled = false;
            button.textContent = "Admin Login";
        }
    }
}

/* ================= ADMIN STATISTICS ================= */

async function loadAdminDashboard() {
    if (!adminToken) return;

    try {
        const data = await adminRequest("stats");

        const stats = data.stats || data;

        if (getElement("totalStudents")) {
            getElement("totalStudents").textContent =
                stats.totalStudents ?? 0;
        }

        if (getElement("activeStudents")) {
            getElement("activeStudents").textContent =
                stats.activeStudents ?? 0;
        }

        if (getElement("blockedStudents")) {
            getElement("blockedStudents").textContent =
                stats.blockedStudents ?? 0;
        }

        await loadAdminStudents();

    } catch (error) {
        console.error(
            "Dashboard error:",
            error.message
        );

        if (
            error.message.toLowerCase().includes("unauthorized") ||
            error.message.toLowerCase().includes("token")
        ) {
            adminToken = "";

            sessionStorage.removeItem(
                ADMIN_TOKEN_KEY
            );

            showAdminLogin();
        }
    }
}

/* ================= ADMIN STUDENT TABLE ================= */

async function loadAdminStudents() {
    const table = getElement("adminStudentTable");

    if (!table) return;

    table.innerHTML = `
        <tr>
            <td colspan="8">Loading students...</td>
        </tr>
    `;

    try {
        const data = await adminRequest("students");

        const students =
            Array.isArray(data)
                ? data
                : data.students || data.data || [];

        renderAdminStudents(students);

    } catch (error) {
        table.innerHTML = `
            <tr>
                <td colspan="8">
                    ${escapeHTML(error.message)}
                </td>
            </tr>
        `;
    }
}

function renderAdminStudents(students) {
    const table = getElement("adminStudentTable");

    if (!table) return;

    table.innerHTML = "";

    if (!students.length) {
        table.innerHTML = `
            <tr>
                <td colspan="8">
                    No students registered yet.
                </td>
            </tr>
        `;

        return;
    }

    students.forEach(student => {
        const id = student.id;
        const name =
            student.full_name || student.name || "N/A";

        const email = student.email || "N/A";
        const status = student.status || "ACTIVE";

        const row = document.createElement("tr");

        row.innerHTML = `
            <td>${escapeHTML(id)}</td>
            <td>${escapeHTML(name)}</td>
            <td>${escapeHTML(email)}</td>
            <td>${escapeHTML(status)}</td>
            <td>${escapeHTML(formatDate(student.created_at))}</td>
            <td>${escapeHTML(formatDate(student.last_login))}</td>

            <td>
                <button class="admin-status-button">
                    ${status === "ACTIVE" ? "Block" : "Activate"}
                </button>
            </td>

            <td>
                <button class="admin-view-chats-button">
                    View Chats
                </button>
            </td>
        `;

        row.querySelector(".admin-status-button")
            .addEventListener("click", () => {
                updateStudentStatus(id, status);
            });

        row.querySelector(".admin-view-chats-button")
            .addEventListener("click", () => {
                loadStudentChats(id, name);
            });

        table.appendChild(row);
    });
}

/* ================= BLOCK / ACTIVATE STUDENT ================= */

async function updateStudentStatus(userId, currentStatus) {
    const newStatus =
        currentStatus === "ACTIVE"
            ? "BLOCKED"
            : "ACTIVE";

    if (!confirm(
        "Change student status to " + newStatus + "?"
    )) {
        return;
    }

    try {
        await adminRequest("student/status", {
            method: "POST",
            body: JSON.stringify({
                userId: String(userId),
                status: newStatus
            })
        });

        alert(
            "Student status updated to " + newStatus + "."
        );

        await loadAdminDashboard();

    } catch (error) {
        alert(error.message);
    }
}
/* =====================================================
   CAMPUSAI - CHAT SEARCH FEATURE
===================================================== */

function createChatSearchUI() {

    const historyContainer = getElement("chatHistoryList");

    if (!historyContainer) return;

    if (getElement("chatSearchWrapper")) return;

    const wrapper = document.createElement("div");

    wrapper.id = "chatSearchWrapper";

    wrapper.innerHTML = `
        <div class="campus-search-box">
            <i class="fa-solid fa-magnifying-glass"></i>

            <input
                type="search"
                id="chatSearchInput"
                placeholder="Search your chats..."
                autocomplete="off"
            >

            <button
                type="button"
                id="clearChatSearch"
                title="Clear search"
            >×</button>
        </div>

        <p id="chatSearchCount"></p>
    `;

    historyContainer.parentNode.insertBefore(
        wrapper,
        historyContainer
    );

    const style = document.createElement("style");

    style.textContent = `
        #chatSearchWrapper {
            padding: 10px;
        }

        .campus-search-box {
            display: flex;
            align-items: center;
            gap: 10px;
            padding: 11px 13px;
            border: 1px solid #334155;
            border-radius: 10px;
            background: #1e293b;
            color: #94a3b8;
        }

        .campus-search-box input {
            width: 100%;
            min-width: 0;
            border: none;
            outline: none;
            background: transparent;
            color: white;
            font-size: 14px;
        }

        .campus-search-box input::placeholder {
            color: #94a3b8;
        }

        .campus-search-box button {
            border: none;
            background: transparent;
            color: white;
            font-size: 22px;
            cursor: pointer;
        }

        #chatSearchCount {
            margin: 8px 2px 0;
            color: #94a3b8;
            font-size: 12px;
        }
    `;

    document.head.appendChild(style);

    const searchInput = getElement("chatSearchInput");
    const clearButton = getElement("clearChatSearch");

   
searchInput.addEventListener("input", function () {

    chatSearchQuery = this.value
        .toLowerCase()
        .trim();

    renderChatHistory();

});

    clearButton.addEventListener("click", () => {

        searchInput.value = "";

        chatSearchQuery = "";

        renderChatHistory();

        searchInput.focus();
    });
}


function searchChats(chatList) {

    const query = String(chatSearchQuery || "")
        .trim()
        .toLowerCase();

    if (!query) {
        return chatList;
    }

    return chatList.filter(chat => {

        const title = String(chat.title || "")
            .toLowerCase();

        const messages = Array.isArray(chat.messages)
            ? chat.messages
            : [];

        const messageMatch = messages.some(message => {

            const text = typeof message === "string"
                ? message
                : String(
                    message.text ||
                    message.message ||
                    ""
                );

            return text.toLowerCase().includes(query);
        });

        return title.includes(query) || messageMatch;
    });
}

/* ================= ADMIN STUDENT CHAT HISTORY ================= */

async function loadStudentChats(userId, studentName) {
    const history = getElement("adminChatHistory");
    const messages = getElement("adminChatMessages");
    const label = getElement("selectedStudentLabel");

    if (history) {
        history.textContent = "Loading chat history...";
    }

    if (messages) {
        messages.innerHTML = "";
    }

    if (label) {
        label.textContent =
            "Chat history: " + studentName;
    }

    try {
        const data = await adminRequest(
            "student/chats",
            {
                method: "POST",
                body: JSON.stringify({
                    userId: String(userId)
                })
            }
        );

        const chatsList =
            Array.isArray(data)
                ? data
                : data.chats || data.sessions || data.data || [];

        renderAdminChatHistory(chatsList);

    } catch (error) {
        if (history) {
            history.textContent = error.message;
        }
    }
}

function renderAdminChatHistory(chatList) {
    const history = getElement("adminChatHistory");

    if (!history) return;

    history.innerHTML = "";

    if (!chatList.length) {
        history.textContent = "No chat history found.";
        return;
    }

    chatList.forEach(chat => {
        const button = document.createElement("button");

        button.textContent =
            (chat.title || "Chat") +
            " - " +
            formatDate(chat.created_at);

        button.addEventListener("click", () => {
            loadAdminChatMessages(chat.id);
        });

        history.appendChild(button);
    });
}

/* ================= ADMIN CHAT MESSAGES ================= */

async function loadAdminChatMessages(sessionId) {
    const container = getElement("adminChatMessages");

    if (!container) return;

    container.textContent = "Loading messages...";

    try {
        const data = await adminRequest(
            "chat/messages",
            {
                method: "POST",
                body: JSON.stringify({
                    sessionId: String(sessionId)
                })
            }
        );

        const messages =
            Array.isArray(data)
                ? data
                : data.messages || data.data || [];

        renderAdminMessages(messages);

    } catch (error) {
        container.textContent = error.message;
    }
}

function renderAdminMessages(messages) {
    const container = getElement("adminChatMessages");

    if (!container) return;

    container.innerHTML = "";

    if (!messages.length) {
        container.textContent = "No messages found.";
        return;
    }

    messages.forEach(message => {
        const item = document.createElement("div");

        const sender =
            String(message.sender || "USER").toUpperCase();

        const content =
            message.message || message.text || "";

        item.className = "admin-message-item";

        const heading = document.createElement("strong");
        heading.textContent = sender;

        const body = document.createElement("p");
        body.textContent = content;

        const date = document.createElement("small");
        date.textContent = formatDate(message.created_at);

        item.appendChild(heading);
        item.appendChild(body);
        item.appendChild(date);

        container.appendChild(item);
    });
}

/* ================= ADMIN LOGOUT ================= */

async function adminLogout() {
    try {
        if (adminToken) {
            await adminRequest("logout", {
                method: "POST"
            });
        }
    } catch (error) {
        console.warn(
            "Admin logout:",
            error.message
        );
    }

    adminToken = "";

    sessionStorage.removeItem(
        ADMIN_TOKEN_KEY
    );

    showAdminLogin();

    if (getElement("adminEmail")) {
        getElement("adminEmail").value = "";
    }

    if (getElement("adminPassword")) {
        getElement("adminPassword").value = "";
    }

    showMessage(
        getElement("adminLoginMessage"),
        "Admin logged out successfully.",
        "success"
    );
}

/* =====================================================
   PDF AI ASSISTANT
===================================================== */

/* ================= PDF RESPONSE HANDLER ================= */

async function readPDFResponse(response) {
    const responseText = await response.text();

    let data = {};

    try {
        data = responseText
            ? JSON.parse(responseText)
            : {};
    } catch (error) {
        throw new Error(
            "Server returned an invalid response."
        );
    }

    if (!response.ok || data.success === false) {
        throw new Error(
            data.error ||
            data.message ||
            "Request failed. HTTP " + response.status
        );
    }

    return data;
}

/* ================= PDF STATUS ================= */

function setPDFStatus(message, type = "normal") {
    const status = getElement("pdfStatus");

    if (!status) return;

    status.textContent = message;

    if (type === "success") {
        status.style.color = "#15803d";
    } else if (type === "error") {
        status.style.color = "#dc2626";
    } else {
        status.style.color = "";
    }
}

/* ================= PDF LOGIN CHECK ================= */

function checkPDFLogin() {
    if (!studentToken) {
        setPDFStatus(
            "Please login as a student first.",
            "error"
        );

        openAuthModal();

        return false;
    }

    return true;
}

/* ================= UPLOAD PDF ================= */

async function uploadPDF() {
    const fileInput = getElement("pdfFileInput");
    const uploadButton = getElement("pdfUploadBtn");
    const answerBox = getElement("pdfAnswer");

    if (!checkPDFLogin()) return;

    if (!fileInput || !uploadButton || !answerBox) {
        console.error(
            "PDF HTML elements are missing."
        );
        return;
    }

    const file = fileInput.files?.[0];

    if (!file) {
        setPDFStatus(
            "Please select a PDF file first.",
            "error"
        );
        return;
    }

    if (
        file.type !== "application/pdf" &&
        !file.name.toLowerCase().endsWith(".pdf")
    ) {
        setPDFStatus(
            "Only PDF files are allowed.",
            "error"
        );
        return;
    }

    if (file.size > 5 * 1024 * 1024) {
        setPDFStatus(
            "PDF size must be 5 MB or less.",
            "error"
        );
        return;
    }

    uploadButton.disabled = true;
    uploadButton.textContent = "Uploading...";

    setPDFStatus(
        "Uploading and processing your PDF..."
    );

    answerBox.textContent =
        "Please wait while CampusAI reads your PDF.";

    try {
        const response = await fetch(
            PDF_UPLOAD_API,
            {
                method: "POST",
                headers: {
                    "Authorization": "Bearer " + studentToken,
                    "Content-Type": "application/pdf"
                },
                body: file
            }
        );

        const data = await readPDFResponse(response);

        setPDFStatus(
            data.message || "PDF uploaded successfully!",
            "success"
        );

        answerBox.textContent =
            "Your PDF is ready. You can now ask questions about it.";

    } catch (error) {
        console.error(
            "PDF Upload Error:",
            error
        );

        setPDFStatus(
            "Upload failed: " + error.message,
            "error"
        );

        answerBox.textContent =
            "PDF upload failed. Please check the error message.";
    } finally {
        uploadButton.disabled = false;

        uploadButton.innerHTML =
            '<i class="fa-solid fa-upload"></i> Upload PDF';
    }
}

/* ================= ASK PDF ================= */

async function askPDF() {
    const questionInput = getElement("pdfQuestionInput");
    const askButton = getElement("pdfAskBtn");
    const answerBox = getElement("pdfAnswer");

    if (!checkPDFLogin()) return;

    if (!questionInput || !askButton || !answerBox) {
        console.error(
            "PDF question HTML elements are missing."
        );
        return;
    }

    const question = questionInput.value.trim();

    if (!question) {
        answerBox.textContent =
            "Please enter a question about your PDF.";

        questionInput.focus();
        return;
    }

    askButton.disabled = true;
    askButton.textContent = "Thinking...";

    answerBox.textContent =
        "CampusAI is reading your PDF and preparing an answer...";

    setPDFStatus("Generating answer...");

    try {
        const response = await fetch(
            PDF_ASK_API,
            {
                method: "POST",
                headers: {
                    "Authorization": "Bearer " + studentToken,
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    question: question
                })
            }
        );

        const data = await readPDFResponse(response);

        const answer =
            data.response ||
            data.reply ||
            data.answer ||
            data.message;

        if (!answer) {
            throw new Error(
                "The server returned an empty answer."
            );
        }

        answerBox.textContent = answer;

        setPDFStatus(
            "Answer generated successfully.",
            "success"
        );

        questionInput.value = "";

    } catch (error) {
        console.error(
            "PDF Question Error:",
            error
        );

        answerBox.textContent =
            "Error: " + error.message;

        setPDFStatus(
            "Unable to answer your question.",
            "error"
        );
    } finally {
        askButton.disabled = false;

        askButton.innerHTML =
            '<i class="fa-solid fa-paper-plane"></i> Ask PDF';
    }
}

/* ================= REMOVE PDF ================= */

async function removePDF() {
    const removeButton = getElement("pdfRemoveBtn");
    const answerBox = getElement("pdfAnswer");
    const fileInput = getElement("pdfFileInput");

    if (!checkPDFLogin()) return;

    if (!removeButton || !answerBox) {
        console.error(
            "PDF Remove HTML elements are missing."
        );
        return;
    }

    if (!confirm(
        "Are you sure you want to remove the uploaded PDF?"
    )) {
        return;
    }

    removeButton.disabled = true;
    removeButton.textContent = "Removing...";

    setPDFStatus("Removing uploaded PDF...");

    try {
        const response = await fetch(
            PDF_REMOVE_API,
            {
                method: "POST",
                headers: {
                    "Authorization": "Bearer " + studentToken
                }
            }
        );

        const data = await readPDFResponse(response);

        if (fileInput) {
            fileInput.value = "";
        }

        answerBox.textContent =
            "PDF removed. Upload another PDF to ask more questions.";

        setPDFStatus(
            data.message || "PDF removed successfully.",
            "success"
        );

    } catch (error) {
        console.error(
            "PDF Remove Error:",
            error
        );

        setPDFStatus(
            "Unable to remove PDF: " + error.message,
            "error"
        );
    } finally {
        removeButton.disabled = false;

        removeButton.innerHTML =
            '<i class="fa-solid fa-trash"></i> Remove PDF';
    }
}

/* =====================================================
   CAMPUSAI - CHAT EXPORT (TXT + PDF)
===================================================== */

/* Get current chat messages */
function getChatExportData() {
    const chat = getCurrentChat();

    if (!chat || !Array.isArray(chat.messages) ||
        chat.messages.length === 0) {
        alert("There are no messages to export.");
        return null;
    }

    return {
        title: chat.title || "CampusAI Chat",
        messages: chat.messages
    };
}

/* Format chat as readable text */
function formatChatForExport(chatData) {
    let content = "CAMPUSAI - CHAT HISTORY\n";
    content += "========================================\n";
    content += "Chat Title: " + chatData.title + "\n";
    content += "Export Date: " + new Date().toLocaleString() + "\n";
    content += "========================================\n\n";

    chatData.messages.forEach((message, index) => {
        const sender =
            message.sender === "user"
                ? "YOU"
                : "CAMPUSAI";

        content += sender + "\n";
        content +=
            message.text +
            "\n";

        if (message.createdAt) {
            content +=
                "Time: " +
                new Date(message.createdAt).toLocaleString() +
                "\n";
        }

        content += "\n----------------------------------------\n\n";
    });

    content += "\nGenerated by CampusAI";

    return content;
}

/* Export current chat as TXT */
function exportChatTXT() {
    const chatData = getChatExportData();

    if (!chatData) return;

    const content = formatChatForExport(chatData);

    const blob = new Blob(
        [content],
        { type: "text/plain;charset=utf-8" }
    );

    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");

    link.href = url;
    link.download =
        "CampusAI-" +
        (chatData.title || "Chat")
            .replace(/[^a-z0-9-_]/gi, "_") +
        ".txt";

    document.body.appendChild(link);
    link.click();
    link.remove();

    URL.revokeObjectURL(url);

    alert("Chat TXT file downloaded successfully!");
}

/* Export current chat as PDF using browser print */
function exportChatPDF() {
    const chatData = getChatExportData();

    if (!chatData) return;

    const printWindow = window.open(
        "",
        "_blank",
        "width=900,height=700"
    );

    if (!printWindow) {
        alert(
            "Pop-up blocked. Please allow pop-ups for CampusAI and try again."
        );
        return;
    }

    const safeTitle = escapeHTML(chatData.title);

    let messageHTML = "";

    chatData.messages.forEach(message => {
        const sender =
            message.sender === "user"
                ? "You"
                : "CampusAI";

        const messageText = escapeHTML(message.text)
            .replace(/\n/g, "<br>");

        const date = message.createdAt
            ? new Date(message.createdAt).toLocaleString()
            : "";

        messageHTML += `
            <div class="message">
                <h3>${sender}</h3>
                <div class="message-text">
                    ${messageText}
                </div>
                <small>${escapeHTML(date)}</small>
            </div>
        `;
    });

    printWindow.document.open();

    printWindow.document.write(`
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset="UTF-8">
            <title>${safeTitle} - CampusAI</title>

            <style>
                * {
                    box-sizing: border-box;
                }

                body {
                    font-family: Arial, sans-serif;
                    padding: 35px;
                    color: #1e293b;
                    line-height: 1.6;
                    background: white;
                }

                h1 {
                    color: #2563eb;
                    margin-bottom: 5px;
                }

                .subtitle {
                    color: #64748b;
                    margin-bottom: 25px;
                }

                .message {
                    border: 1px solid #e2e8f0;
                    border-radius: 10px;
                    padding: 15px;
                    margin-bottom: 18px;
                    page-break-inside: avoid;
                }

                .message h3 {
                    color: #2563eb;
                    margin: 0 0 8px;
                }

                .message-text {
                    white-space: normal;
                    overflow-wrap: anywhere;
                }

                .message small {
                    display: block;
                    color: #64748b;
                    margin-top: 10px;
                }

                .footer {
                    margin-top: 30px;
                    border-top: 1px solid #ddd;
                    padding-top: 12px;
                    color: #64748b;
                    font-size: 12px;
                }

                @media print {
                    body {
                        padding: 10px;
                    }
                }
            </style>
        </head>

        <body>
            <h1>CampusAI Chat History</h1>

            <div class="subtitle">
                <strong>Chat:</strong> ${safeTitle}<br>
                <strong>Exported:</strong>
                ${escapeHTML(new Date().toLocaleString())}
            </div>

            ${messageHTML}

            <div class="footer">
                Generated by CampusAI
            </div>

            <script>
                window.onload = function() {
                    window.print();
                };
            <\/script>
        </body>
        </html>
    `);

    printWindow.document.close();
}

/* ================= APPLICATION INITIALIZATION ================= */

function initializeApplication() {
    createAuthModal();

createChatSearchUI();

updateProfile();

    if (chats.length > 0) {
        currentChatId = chats[0].id;
    } else {
        const chat = createNewChat();

        chats.push(chat);
        currentChatId = chat.id;

        saveChats();
    }

    renderChatHistory();
    renderMessages();

    const input = getElement("userInput");

    if (input) {
        input.addEventListener("keydown", event => {
            if (
                event.key === "Enter" &&
                !event.shiftKey
            ) {
                event.preventDefault();
                sendMessage();
            }
        });
    }

    const pdfQuestionInput =
        getElement("pdfQuestionInput");

    if (pdfQuestionInput) {
        pdfQuestionInput.addEventListener(
            "keydown",
            event => {
                if (
                    event.key === "Enter" &&
                    !event.shiftKey
                ) {
                    event.preventDefault();
                    askPDF();
                }
            }
        );
    }

    if (adminToken) {
        console.log("Admin token found.");
    }

    console.log(
        "CampusAI frontend initialized successfully."
    );

    console.log(
        "CampusAI PDF Assistant loaded successfully."
    );
}

/* ================= START APPLICATION ================= */

if (document.readyState === "loading") {
    document.addEventListener(
        "DOMContentLoaded",
        initializeApplication
    );
} else {
    initializeApplication();
    const chatInput = document.getElementById("userInput");

if (chatInput) {
    chatInput.value = "";
}
}

/* ================= VOICE ASSISTANT ================= */

const voiceBtn = document.getElementById("voiceBtn");
const stopVoiceBtn = document.getElementById("stopVoiceBtn");
const voiceStatus = document.getElementById("voiceStatus");
const userInput = document.getElementById("userInput");

let recognition = null;

const SpeechRecognition =
    window.SpeechRecognition ||
    window.webkitSpeechRecognition;

if (SpeechRecognition) {

    recognition = new SpeechRecognition();

    recognition.lang = "en-IN";
    recognition.continuous = false;
    recognition.interimResults = false;

    recognition.onstart = function () {
        voiceStatus.textContent = "Listening... Speak now.";
        voiceBtn.disabled = true;
        stopVoiceBtn.disabled = false;
    };

    recognition.onresult = function (event) {

        const spokenText =
            event.results[0][0].transcript;

        userInput.value = spokenText;

        voiceStatus.textContent =
            "You said: " + spokenText;

        voiceBtn.disabled = false;
        stopVoiceBtn.disabled = true;

        // Automatically send the question
        sendMessage();
    };

    recognition.onerror = function (event) {

        voiceStatus.textContent =
            "Voice error: " + event.error;

        voiceBtn.disabled = false;
        stopVoiceBtn.disabled = true;
    };

    recognition.onend = function () {
        voiceBtn.disabled = false;
        stopVoiceBtn.disabled = true;
    };

    voiceBtn.addEventListener("click", function () {
        try {
            recognition.start();
        } catch (error) {
            voiceStatus.textContent =
                "Voice recognition is already running.";
        }
    });

    stopVoiceBtn.addEventListener("click", function () {
        recognition.stop();
        voiceStatus.textContent = "Voice stopped.";
    });

} else {

    voiceStatus.textContent =
        "Voice recognition is not supported. Please use Google Chrome.";
    
    voiceBtn.disabled = true;
    stopVoiceBtn.disabled = true;
}
const clearInputBtn = document.getElementById("clearInputBtn");

if (clearInputBtn && userInput) {
    clearInputBtn.addEventListener("click", function () {
        userInput.value = "";
        userInput.focus();
    });
}

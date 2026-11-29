// SCRS frontend: plain JS, no build step. All server data is inserted with textContent (via h()),
// never innerHTML, so complaint text cannot inject markup.

const TOKEN_KEY = 'scrs_token';
const STATUS_LABELS = {
    NEW: 'New',
    ASSIGNED: 'Assigned',
    IN_PROGRESS: 'In progress',
    RESOLUTION_ANNOUNCED: 'Resolved',
    CONFIRMED_BY_STUDENT: 'Confirmed',
    CLOSED: 'Closed',
};
const TYPE_LABELS = { ACADEMIC: 'Academic', FACILITY: 'Facility', ADMINISTRATION: 'Administration', IT: 'IT' };

let currentUser = null;

// ---------------- helpers ----------------

function h(tag, attrs = {}, ...children) {
    const el = document.createElement(tag);
    for (const [k, v] of Object.entries(attrs)) {
        if (v === null || v === undefined || v === false) continue;
        if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
        else if (k === 'class') el.className = v;
        else el.setAttribute(k, v === true ? '' : v);
    }
    for (const c of children.flat()) {
        if (c === null || c === undefined || c === false) continue;
        el.append(c instanceof Node ? c : document.createTextNode(String(c)));
    }
    return el;
}

const $ = (id) => document.getElementById(id);
const fmtDate = (iso) => (iso ? new Date(iso).toLocaleString() : '—');
const badge = (status) => h('span', { class: `badge ${status}` }, STATUS_LABELS[status] || status);
const isStaff = () => currentUser && (currentUser.role === 'STAFF' || currentUser.role === 'ADMIN');

function showError(err) {
    const box = $('error');
    const msg = err && err.message ? err.message : String(err);
    if (box) box.textContent = msg;
    else alert(msg);
}

async function api(path, { method = 'GET', body, form } = {}) {
    const headers = {};
    const token = localStorage.getItem(TOKEN_KEY);
    if (token) headers.Authorization = `Bearer ${token}`;
    if (body !== undefined) headers['Content-Type'] = 'application/json';

    const res = await fetch(path, {
        method,
        headers,
        body: form || (body !== undefined ? JSON.stringify(body) : undefined),
    });

    if (res.status === 401 && !path.startsWith('/api/auth/')) {
        localStorage.removeItem(TOKEN_KEY);
        location.href = 'login.html';
        throw new Error('Session expired');
    }
    if (res.status === 204) return null;

    const data = res.headers.get('content-type')?.includes('json') ? await res.json() : null;
    if (!res.ok) {
        // ProblemDetail: { detail, errors: { field: message } }
        const fieldErrors = data?.errors ? Object.entries(data.errors).map(([f, m]) => `${f}: ${m}`).join('; ') : '';
        throw new Error(fieldErrors || data?.detail || `Request failed (${res.status})`);
    }
    return data;
}

function fillSelect(select, labels) {
    for (const [value, label] of Object.entries(labels)) select.append(h('option', { value }, label));
}

// hide elements meant for other roles: data-role="STAFF ADMIN"
function applyRoleVisibility() {
    document.querySelectorAll('[data-role]').forEach((el) => {
        const roles = el.dataset.role.split(' ');
        el.style.display = currentUser && roles.includes(currentUser.role) ? '' : 'none';
    });
}

// ---------------- auth ----------------

async function login() {
    try {
        const res = await api('/api/auth/login', {
            method: 'POST',
            body: { email: $('loginEmail').value, password: $('loginPassword').value },
        });
        localStorage.setItem(TOKEN_KEY, res.token);
        location.href = 'dashboard.html';
    } catch (e) {
        showError(e);
    }
}

async function register() {
    try {
        const res = await api('/api/auth/register', {
            method: 'POST',
            body: {
                firstName: $('firstName').value,
                lastName: $('lastName').value,
                email: $('email').value,
                studentId: $('studentId').value || null,
                password: $('password').value,
            },
        });
        localStorage.setItem(TOKEN_KEY, res.token);
        location.href = 'dashboard.html';
    } catch (e) {
        showError(e);
    }
}

function logout() {
    localStorage.removeItem(TOKEN_KEY);
    location.href = 'login.html';
}

async function requireAuth() {
    if (!localStorage.getItem(TOKEN_KEY)) {
        location.href = 'login.html';
        return new Promise(() => {});
    }
    currentUser = await api('/api/users/me');
    const who = $('whoami');
    if (who) who.textContent = `${currentUser.firstName} ${currentUser.lastName} · ${currentUser.role}`;
    applyRoleVisibility();
    return currentUser;
}

// ---------------- list screens ----------------

function renderTable(page, { showAuthor }) {
    const list = $('complaintsList');
    list.replaceChildren();
    if (page.content.length === 0) {
        list.append(h('div', { class: 'empty' }, 'No complaints here yet.'));
    } else {
        const rows = page.content.map((c) =>
            h('tr', { onclick: () => (location.href = `complaint.html?id=${c.id}`) },
                h('td', {}, `#${c.id}`),
                h('td', {}, c.title),
                h('td', {}, TYPE_LABELS[c.type] || c.type),
                h('td', {}, badge(c.status)),
                h('td', {}, showAuthor ? (c.createdBy?.fullName ?? '—') : (c.department?.name ?? '—')),
                h('td', {}, c.assignedTo?.fullName ?? '—'),
                h('td', {}, fmtDate(c.updatedAt))));
        list.append(h('div', { class: 'table-wrap' }, h('table', { class: 'table' },
            h('thead', {}, h('tr', {},
                h('th', {}, 'ID'), h('th', {}, 'Title'), h('th', {}, 'Type'), h('th', {}, 'Status'),
                h('th', {}, showAuthor ? 'Student' : 'Department'), h('th', {}, 'Assignee'), h('th', {}, 'Updated'))),
            h('tbody', {}, rows))));
    }
    renderPager(page);
}

let reloadPage = () => {};

function renderPager(page) {
    const pager = $('pager');
    pager.replaceChildren();
    if (page.totalPages <= 1) return;
    pager.append(
        h('button', { disabled: page.page === 0, onclick: () => reloadPage(page.page - 1) }, '‹ Prev'),
        h('span', {}, `Page ${page.page + 1} of ${page.totalPages}`),
        h('button', { disabled: page.page + 1 >= page.totalPages, onclick: () => reloadPage(page.page + 1) }, 'Next ›'));
}

async function initDashboard() {
    fillSelect($('filterStatus'), STATUS_LABELS);
    fillSelect($('filterType'), TYPE_LABELS);
    if (isStaff()) {
        $('pageTitle').textContent = 'All Complaints';
        const stats = await api('/api/complaints/stats');
        $('stats').replaceChildren(...Object.entries(stats).map(([s, n]) =>
            h('div', { class: 'stat' }, h('b', {}, n), STATUS_LABELS[s])));
    }
    reloadPage = loadComplaints;
    loadComplaints(0);
}

async function loadComplaints(pageNo = 0) {
    const params = new URLSearchParams({ page: pageNo, size: 15 });
    if ($('filterStatus').value) params.set('status', $('filterStatus').value);
    if ($('filterType').value) params.set('type', $('filterType').value);
    if ($('filterMine')?.checked) params.set('assignedToMe', 'true');
    try {
        renderTable(await api(`/api/complaints?${params}`), { showAuthor: isStaff() });
    } catch (e) {
        showError(e);
    }
}

async function loadPublic(pageNo = 0) {
    reloadPage = loadPublic;
    renderTable(await api(`/api/complaints/public?page=${pageNo}&size=15`), { showAuthor: false });
}

// ---------------- create ----------------

async function initCreateForm() {
    fillSelect($('type'), TYPE_LABELS);
    const departments = await api('/api/departments');
    departments.forEach((d) => $('department').append(h('option', { value: d.id }, d.name)));
}

async function createComplaint() {
    const btn = $('submitBtn');
    btn.disabled = true;
    try {
        const complaint = await api('/api/complaints', {
            method: 'POST',
            body: {
                title: $('title').value,
                description: $('description').value,
                type: $('type').value,
                departmentId: $('department').value ? Number($('department').value) : null,
            },
        });
        for (const file of $('files').files) {
            const form = new FormData();
            form.append('file', file);
            await api(`/api/complaints/${complaint.id}/files`, { method: 'POST', form });
        }
        location.href = `complaint.html?id=${complaint.id}`;
    } catch (e) {
        showError(e);
        btn.disabled = false;
    }
}

// ---------------- details ----------------

const complaintId = () => new URLSearchParams(location.search).get('id');

async function initDetails() {
    try {
        renderDetails(await api(`/api/complaints/${complaintId()}`));
    } catch (e) {
        $('details').replaceChildren(h('div', { class: 'empty' }, e.message));
    }
}

async function runAction(path, body) {
    try {
        const updated = await api(`/api/complaints/${complaintId()}${path}`, { method: 'POST', body });
        renderDetails(updated);
    } catch (e) {
        alert(e.message);
    }
}

function renderDetails(c) {
    const mine = c.createdBy && c.createdBy.id === currentUser.id;
    const assignee = c.assignedTo && c.assignedTo.id === currentUser.id;
    const admin = currentUser.role === 'ADMIN';

    const panels = [
        h('div', { class: 'panel' },
            h('div', { class: 'page-head' }, h('h2', {}, `#${c.id} ${c.title}`), badge(c.status)),
            h('p', { class: 'pre' }, c.description),
            h('div', { class: 'meta muted' },
                h('span', {}, `Type: ${TYPE_LABELS[c.type] || c.type}`),
                h('span', {}, `Department: ${c.department?.name ?? 'not routed'}`),
                c.createdBy && h('span', {}, `Student: ${c.createdBy.fullName}`),
                h('span', {}, `Assignee: ${c.assignedTo?.fullName ?? '—'}`),
                h('span', {}, `Submitted: ${fmtDate(c.createdAt)}`),
                h('span', {}, `Updated: ${fmtDate(c.updatedAt)}`))),
    ];

    if (c.resolution) {
        panels.push(h('div', { class: 'panel' }, h('h3', {}, 'Resolution'), h('p', { class: 'pre' }, c.resolution)));
    }

    const actions = actionPanel(c, { mine, assignee, admin });
    if (actions) panels.push(actions);

    if (c.status === 'RESOLUTION_ANNOUNCED' || c.status === 'CONFIRMED_BY_STUDENT' || c.status === 'CLOSED') {
        panels.push(votePanel(c));
    }
    if (mine || isStaff()) panels.push(filesPanel(c, mine));

    panels.push(h('div', { class: 'panel' }, h('h3', {}, 'History'),
        h('ul', { class: 'timeline' }, c.history.map((e) =>
            h('li', {},
                h('b', {}, STATUS_LABELS[e.to] || e.to), ' · ', fmtDate(e.changedAt),
                e.changedBy && ` · ${e.changedBy.fullName}`,
                e.comment && h('div', { class: 'muted' }, e.comment))))));

    $('details').replaceChildren(...panels);
}

function actionPanel(c, { mine, assignee, admin }) {
    const items = [];
    const textarea = (id, placeholder) => h('textarea', { id, rows: 3, placeholder });

    if (isStaff() && ['NEW', 'ASSIGNED', 'IN_PROGRESS'].includes(c.status)) {
        const select = h('select', { id: 'assignSelect' }, h('option', { value: '' }, 'Choose staff…'));
        api('/api/users/staff').then((staff) =>
            staff.forEach((s) => select.append(h('option', { value: s.id }, `${s.firstName} ${s.lastName} (${s.role})`))));
        items.push(h('div', { class: 'actions' }, select,
            h('button', {
                class: 'btn-primary',
                onclick: () => select.value && runAction('/assign', { staffId: Number(select.value) }),
            }, c.assignedTo ? 'Reassign' : 'Assign')));
    }
    if ((assignee || admin) && c.status === 'ASSIGNED') {
        items.push(h('div', { class: 'actions' },
            h('button', { class: 'btn-primary', onclick: () => runAction('/start') }, 'Start work')));
    }
    if ((assignee || admin) && c.status === 'IN_PROGRESS') {
        items.push(h('div', { class: 'actions' }, textarea('resolutionText', 'Describe how the issue was resolved'),
            h('button', {
                class: 'btn-primary',
                onclick: () => runAction('/resolve', { resolution: $('resolutionText').value }),
            }, 'Announce resolution')));
    }
    if (mine && c.status === 'RESOLUTION_ANNOUNCED') {
        items.push(h('div', { class: 'actions' }, textarea('confirmComment', 'Comment (required if you reject)'),
            h('button', { class: 'btn-primary', onclick: () => runAction('/confirm', { accepted: true, comment: $('confirmComment').value || null }) }, 'Accept resolution'),
            h('button', { class: 'btn-outline', onclick: () => runAction('/confirm', { accepted: false, comment: $('confirmComment').value || null }) }, 'Reject — not fixed')));
    }
    if (isStaff() && c.status !== 'CLOSED') {
        items.push(h('div', { class: 'actions' },
            h('button', { class: 'btn-outline', onclick: () => confirm('Close this complaint?') && runAction('/close') }, 'Close complaint')));
    }
    if ((mine && c.status === 'NEW') || admin) {
        items.push(h('div', { class: 'actions' },
            h('button', {
                class: 'btn-outline',
                onclick: async () => {
                    if (!confirm('Delete this complaint permanently?')) return;
                    try {
                        await api(`/api/complaints/${c.id}`, { method: 'DELETE' });
                        location.href = 'dashboard.html';
                    } catch (e) {
                        alert(e.message);
                    }
                },
            }, 'Delete')));
    }
    return items.length ? h('div', { class: 'panel' }, h('h3', {}, 'Actions'), items) : null;
}

function votePanel(c) {
    const panel = h('div', { class: 'panel' }, h('h3', {}, 'Rating'));
    const summary = h('p', { class: 'muted' });
    const stars = h('div', { class: 'stars' });

    const draw = (v) => {
        summary.textContent = v.voteCount
            ? `${v.averageRating} / 5 from ${v.voteCount} vote${v.voteCount === 1 ? '' : 's'}`
            : 'No ratings yet';
        stars.replaceChildren();
        if (currentUser.role !== 'STUDENT') return;
        for (let i = 1; i <= 5; i++) {
            stars.append(h('button', {
                class: v.myRating && i <= v.myRating ? 'on' : '',
                title: `Rate ${i}`,
                onclick: async () => {
                    try {
                        draw(await api(`/api/complaints/${c.id}/vote`, { method: 'PUT', body: { rating: i } }));
                    } catch (e) {
                        alert(e.message);
                    }
                },
            }, '★'));
        }
    };
    draw(c.votes);
    panel.append(summary, stars);
    return panel;
}

function filesPanel(c, mine) {
    const list = h('ul');
    const draw = (files) => {
        list.replaceChildren(...(files.length ? files : [null]).map((f) => f
            ? h('li', {},
                h('a', { href: '#', onclick: (e) => { e.preventDefault(); downloadFile(c.id, f); } }, f.name),
                h('span', { class: 'muted' }, ` · ${(f.size / 1024).toFixed(0)} KB`),
                (mine || currentUser.role === 'ADMIN') && h('button', {
                    class: 'btn-outline',
                    style: 'margin-left:8px',
                    onclick: async () => {
                        await api(`/api/complaints/${c.id}/files/${f.id}`, { method: 'DELETE' });
                        draw(await api(`/api/complaints/${c.id}/files`));
                    },
                }, 'Remove'))
            : h('li', { class: 'muted' }, 'No attachments')));
    };
    draw(c.files);

    const input = h('input', { type: 'file', accept: '.jpg,.jpeg,.png,.gif,.pdf,.txt,.doc,.docx' });
    const upload = c.status !== 'CLOSED' && h('div', { class: 'actions' }, input,
        h('button', {
            class: 'btn-outline',
            onclick: async () => {
                if (!input.files[0]) return;
                const form = new FormData();
                form.append('file', input.files[0]);
                try {
                    await api(`/api/complaints/${c.id}/files`, { method: 'POST', form });
                    input.value = '';
                    draw(await api(`/api/complaints/${c.id}/files`));
                } catch (e) {
                    alert(e.message);
                }
            },
        }, 'Upload'));

    return h('div', { class: 'panel' }, h('h3', {}, 'Attachments'), list, upload);
}

// files need the Authorization header, so a plain <a href> would not work
async function downloadFile(complaintIdValue, file) {
    const res = await fetch(`/api/complaints/${complaintIdValue}/files/${file.id}`, {
        headers: { Authorization: `Bearer ${localStorage.getItem(TOKEN_KEY)}` },
    });
    if (!res.ok) return alert('Could not download the file');
    const url = URL.createObjectURL(await res.blob());
    const a = h('a', { href: url, download: file.name });
    document.body.append(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
}

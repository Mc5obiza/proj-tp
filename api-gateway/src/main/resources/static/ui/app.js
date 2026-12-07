(function () {
    'use strict';

    const TOKEN_KEY = 'medapp.token';
    const ROLE_KEY = 'medapp.role';
    const EXPIRY_KEY = 'medapp.expiresAt';
    const NOTIFICATION_POLL_ERROR = 'Could not refresh notifications. Retrying automatically.';
    const state = {
        token: null,
        role: null,
        doctor: null,
        userId: null,
        availabilityRequest: 0,
        notificationStreamController: null,
        notificationPollTimer: null,
        notificationPollController: null,
        notificationPollInFlight: false,
        notificationPollHadError: false,
        notificationsLoaded: false,
        notifications: []
    };
    const $ = (selector) => document.querySelector(selector);
    const notice = $('#notice');

    function showNotice(message, isError) {
        notice.textContent = message;
        notice.classList.toggle('error', Boolean(isError));
        notice.classList.remove('hidden');
    }

    function clearNotice() {
        notice.classList.add('hidden');
        notice.textContent = '';
    }

    function formObject(form) {
        return Object.fromEntries(new FormData(form).entries());
    }

    function setSession(token, role, expiresIn) {
        const expiresAt = Date.now() + Number(expiresIn || 3600) * 1000;
        state.token = token;
        state.role = role;
        localStorage.setItem(TOKEN_KEY, token);
        localStorage.setItem(ROLE_KEY, role || '');
        localStorage.setItem(EXPIRY_KEY, String(expiresAt));
        renderSession();
    }

    function clearSession() {
        stopNotificationPolling();
        state.token = null;
        state.role = null;
        if (state.notificationStreamController) {
            state.notificationStreamController.abort();
            state.notificationStreamController = null;
        }
        state.notifications = [];
        state.notificationPollHadError = false;
        state.notificationsLoaded = false;
        state.doctor = null;
        state.userId = null;
        state.availabilityRequest++;
        $('#patient-appointment-results').replaceChildren(textNode('Your appointments will appear here.'));
        $('#doctor-appointment-results').replaceChildren(textNode('Your appointment list will appear here.'));
        $('#doctor-slot-results').replaceChildren(textNode('Your open slots will appear here.'));
        $('#doctor-profile').replaceChildren(textNode('Sign in with a doctor account to load your profile.'));
        setDoctorActionsEnabled(false);
        $('#booking-form').reset();
        $('#booking-form').querySelector('button[type="submit"]').disabled = true;
        $('#availability-form').elements.doctorId.value = '';
        $('#selected-doctor-label').value = 'Choose a doctor above';
        $('#selected-slot-label').textContent = 'Select an available time to continue.';
        $('#slot-results').replaceChildren(textNode('Choose a doctor and date to see available times.'));
        localStorage.removeItem(TOKEN_KEY);
        localStorage.removeItem(ROLE_KEY);
        localStorage.removeItem(EXPIRY_KEY);
        renderSession();
    }

    function renderSession() {
        const loggedIn = Boolean(state.token);
        $('#auth-section').classList.toggle('hidden', loggedIn);
        $('#workspace').classList.toggle('hidden', !loggedIn);
        $('#logout-button').classList.toggle('hidden', !loggedIn);
        $('#session-label').textContent = loggedIn ? `Signed in · ${state.role || 'User'}` : 'Not signed in';
        $('#role-pill').textContent = state.role || '';
        document.querySelectorAll('[data-role]').forEach((section) => {
            const roles = section.dataset.role.split(',').map((role) => role.trim());
            section.classList.toggle('hidden', !loggedIn || !roles.includes(state.role));
        });
        $('#all-notifications-form').classList.toggle('hidden', state.role !== 'ADMIN');
        $('#notification-stream-toggle').classList.toggle('hidden', state.role !== 'ADMIN');
        $('#notification-stream-toggle').textContent = state.notificationStreamController ? 'Stop live feed' : 'Start live feed';
        if (loggedIn && state.role === 'MEDECIN') startNotificationPolling();
        else stopNotificationPolling();
        const roleCopy = {
            PATIENT: ['Your care, made simple', 'Find a trusted doctor, choose a time, and manage your upcoming visits.'],
            MEDECIN: ['Your practice, organized', 'Manage your schedule, review upcoming visits, and keep private clinical notes.'],
            ADMIN: ['MedApp administration', 'Manage doctor records and keep the service running smoothly.']
        }[state.role];
        $('#welcome-title').textContent = roleCopy ? roleCopy[0] : 'Welcome back';
        const hero = state.role === 'MEDECIN'
            ? ['Care teams,', 'working in sync.']
            : state.role === 'ADMIN' ? ['A better way to', 'manage care.'] : ['Care that keeps', 'moving forward.'];
        const heroAccent = document.createElement('span');
        heroAccent.textContent = hero[1];
        $('#hero-title').replaceChildren(document.createTextNode(`${hero[0]} `), heroAccent);
        $('#hero-copy').textContent = roleCopy ? roleCopy[1] : 'Find a doctor, book a visit, and keep your care organized in one place.';
        $('#workspace-kicker').textContent = state.role === 'MEDECIN' ? 'DOCTOR WORKSPACE'
            : state.role === 'ADMIN' ? 'ADMIN WORKSPACE' : 'CUSTOMER WORKSPACE';
        if (!loggedIn) {
            state.doctor = null;
            state.userId = null;
            $('#account-details').replaceChildren(textNode('Sign in to load your profile.'));
            $('#notification-list').replaceChildren(textNode('Sign in to see notifications for your account.'));
        }
    }

    function textNode(message) {
        const paragraph = document.createElement('p');
        paragraph.className = 'muted';
        paragraph.textContent = message;
        return paragraph;
    }

    function setDoctorActionsEnabled(enabled) {
        $('#slot-form').querySelectorAll('input, button').forEach((control) => {
            control.disabled = !enabled;
        });
        $('#doctor-availability-form').querySelectorAll('input, button').forEach((control) => {
            control.disabled = !enabled;
        });
        $('#doctor-appointments-refresh').disabled = !enabled;
    }

    function appendDataLine(container, label, value) {
        const line = document.createElement('p');
        line.className = 'data-line';
        const strong = document.createElement('strong');
        strong.textContent = `${label}: `;
        line.append(strong, document.createTextNode(value == null || value === '' ? '—' : String(value)));
        container.append(line);
    }

    function api(path, options) {
        const requestOptions = Object.assign({ method: 'GET', headers: { Accept: 'application/json' } }, options || {});
        requestOptions.headers = Object.assign({}, requestOptions.headers);
        if (state.token) requestOptions.headers.Authorization = `Bearer ${state.token}`;
        if (requestOptions.body && typeof requestOptions.body !== 'string') {
            requestOptions.headers['Content-Type'] = 'application/json';
            requestOptions.body = JSON.stringify(requestOptions.body);
        }
        return fetch(path, requestOptions).then(async (response) => {
            const bodyText = await response.text();
            let body = null;
            if (bodyText) {
                try { body = JSON.parse(bodyText); } catch (_) { body = bodyText; }
            }
            if (!response.ok) {
                if (response.status === 401 && state.token) {
                    clearSession();
                    showNotice('Your session has expired. Please sign in again.', true);
                }
                const message = body && typeof body === 'object'
                    ? (body.message || body.error || `Request failed (${response.status})`)
                    : (body || `Request failed (${response.status})`);
                const error = new Error(message);
                error.status = response.status;
                throw error;
            }
            return body;
        });
    }

    function run(action) {
        clearNotice();
        return Promise.resolve().then(action).catch((error) => {
            showNotice(error.message || 'Something went wrong. Please try again.', true);
        });
    }

    function fillAccount(user) {
        const box = $('#account-details');
        box.replaceChildren();
        appendDataLine(box, 'Name', [user.firstName, user.lastName].filter(Boolean).join(' '));
        appendDataLine(box, 'Email', user.email);
        appendDataLine(box, 'Role', user.role || state.role);
        appendDataLine(box, 'User ID', user.id || user.userId);
    }

    async function loadProfile() {
        const user = await api('/auth/me');
        state.userId = user.id || user.userId;
        fillAccount(user);
    }

    function localDate() {
        const date = new Date();
        return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
    }

    async function loadRoleWorkspace() {
        if (state.role === 'PATIENT') {
            $('#availability-form').elements.date.value = $('#availability-form').elements.date.value || localDate();
            await Promise.all([loadDoctorDirectory(), loadPatientAppointments()]);
        } else if (state.role === 'MEDECIN') {
            $('#doctor-availability-form').elements.date.value = $('#doctor-availability-form').elements.date.value || localDate();
            setDoctorActionsEnabled(false);
            try {
                await loadOwnDoctor();
            } catch (error) {
                if (error.status !== 404) throw error;
                const userSuffix = state.userId ? ` (user ID ${state.userId})` : '';
                $('#doctor-profile').replaceChildren(textNode(
                    `No doctor profile is linked to this account${userSuffix}. Ask an administrator to link your account, then refresh.`
                ));
                $('#doctor-appointment-results').replaceChildren(textNode(
                    'Appointments are unavailable until an administrator links your doctor profile.'
                ));
                $('#doctor-slot-results').replaceChildren(textNode(
                    'Availability management is unavailable until an administrator links your doctor profile.'
                ));
                return false;
            }
            await loadDoctorAppointments();
        } else if (state.role === 'ADMIN') {
            await loadDoctorDirectory();
        }
        return true;
    }

    async function loadOwnDoctor() {
        const doctor = await api('/doctors/me');
        if (!doctor || !doctor.id) {
            const error = new Error('The doctor profile response did not include a doctor ID.');
            error.status = 502;
            throw error;
        }
        state.doctor = doctor;
        $('#slot-form').elements.doctorId.value = doctor.id;
        setDoctorActionsEnabled(true);
        const box = $('#doctor-profile');
        box.replaceChildren();
        const line = document.createElement('p');
        line.className = 'doctor-profile-line';
        const name = document.createElement('strong');
        name.textContent = `Dr. ${[doctor.firstName, doctor.lastName].filter(Boolean).join(' ')}`;
        line.append(name, document.createTextNode(` · ${doctor.specialty || 'Specialty not listed'}`));
        box.append(line);
    }

    async function loadNotifications(global, options) {
        if (!state.token) return;
        const requestToken = state.token;
        const path = global ? $('#all-notifications-form').elements.type.value.trim() : null;
        const url = global
            ? `/notifications${path ? `?type=${encodeURIComponent(path.toUpperCase())}` : ''}`
            : '/notifications/me';
        const requestOptions = options && options.signal ? { signal: options.signal } : undefined;
        const notifications = await api(url, requestOptions);
        if (state.token !== requestToken) return;
        const nextNotifications = Array.isArray(notifications) ? notifications : [];
        const changed = !state.notificationsLoaded || JSON.stringify(nextNotifications) !== JSON.stringify(state.notifications);
        state.notifications = nextNotifications;
        state.notificationsLoaded = true;
        if (changed) renderNotifications(state.notifications);
    }

    function startNotificationPolling() {
        if (state.notificationPollTimer || !state.token || state.role !== 'MEDECIN') return;
        state.notificationPollTimer = window.setInterval(pollDoctorNotifications, 5000);
    }

    function stopNotificationPolling() {
        if (state.notificationPollTimer) {
            window.clearInterval(state.notificationPollTimer);
            state.notificationPollTimer = null;
        }
        if (state.notificationPollController) {
            state.notificationPollController.abort();
            state.notificationPollController = null;
        }
        state.notificationPollInFlight = false;
    }

    async function pollDoctorNotifications() {
        if (!state.token || state.role !== 'MEDECIN' || document.hidden || state.notificationPollInFlight) return;
        const controller = new AbortController();
        state.notificationPollController = controller;
        state.notificationPollInFlight = true;
        try {
            await loadNotifications(false, { signal: controller.signal });
            if (state.notificationPollHadError) {
                state.notificationPollHadError = false;
                if (notice.textContent === NOTIFICATION_POLL_ERROR) clearNotice();
            }
        } catch (error) {
            if (error.name !== 'AbortError' && state.token && state.role === 'MEDECIN') {
                if (!state.notificationPollHadError) {
                    state.notificationPollHadError = true;
                    showNotice(NOTIFICATION_POLL_ERROR, true);
                }
            }
        } finally {
            if (state.notificationPollController === controller) {
                state.notificationPollController = null;
                state.notificationPollInFlight = false;
            }
        }
    }

    function renderNotifications(notifications) {
        const list = $('#notification-list');
        list.replaceChildren();
        if (!notifications.length) {
            list.append(textNode('No notifications yet. New updates will appear here.'));
            return;
        }
        notifications.forEach((notification) => {
            const item = document.createElement('article');
            item.className = 'item-card';
            const top = document.createElement('div');
            top.className = 'item-card-top';
            const content = document.createElement('div');
            const title = document.createElement('h3');
            title.className = 'item-title';
            title.textContent = notification.subject || notification.type || 'Notification';
            const message = document.createElement('p');
            message.className = 'item-meta';
            message.textContent = notification.message || '';
            content.append(title, message);
            const status = document.createElement('span');
            status.className = 'status';
            status.textContent = notification.status || notification.type || 'New';
            top.append(content, status);
            item.append(top);
            if (state.role === 'ADMIN' && notification.recipientEmail) {
                const recipient = document.createElement('p');
                recipient.className = 'item-meta';
                recipient.textContent = `To: ${notification.recipientEmail}`;
                item.append(recipient);
            }
            const date = document.createElement('p');
            date.className = 'item-meta';
            date.textContent = notification.createdAt ? new Date(notification.createdAt).toLocaleString() : '';
            item.append(date);
            list.append(item);
        });
    }

    async function startNotificationStream() {
        const controller = new AbortController();
        state.notificationStreamController = controller;
        $('#notification-stream-toggle').textContent = 'Stop live feed';
        try {
            const response = await fetch('/notifications/stream', {
                headers: { Authorization: `Bearer ${state.token}`, Accept: 'text/event-stream' },
                signal: controller.signal
            });
            if (!response.ok) {
                if (response.status === 401) {
                    clearSession();
                    throw new Error('Your session has expired. Please sign in again.');
                }
                if (response.status === 403) throw new Error('The live notification feed is only available to administrators.');
                throw new Error(`Could not start live feed (${response.status}).`);
            }
            if (!response.body) throw new Error('This browser does not support the live notification feed.');
            const reader = response.body.getReader();
            const decoder = new TextDecoder();
            let buffer = '';
            while (!controller.signal.aborted) {
                const { value, done } = await reader.read();
                if (done) break;
                buffer += decoder.decode(value, { stream: true }).replace(/\r\n/g, '\n');
                let boundary = buffer.indexOf('\n\n');
                while (boundary >= 0) {
                    const eventText = buffer.slice(0, boundary);
                    buffer = buffer.slice(boundary + 2);
                    const data = eventText.split('\n').filter((line) => line.startsWith('data:'))
                        .map((line) => line.slice(5).trim()).join('\n');
                    if (data) {
                        try {
                            const notification = JSON.parse(data);
                            state.notifications = [notification, ...state.notifications]
                                .filter((entry, index, entries) => entries.findIndex((item) => item.id === entry.id) === index)
                                .slice(0, 100);
                            renderNotifications(state.notifications);
                        } catch (_) {
                            showNotice('A live notification could not be displayed.', true);
                        }
                    }
                    boundary = buffer.indexOf('\n\n');
                }
            }
            reader.releaseLock();
        } catch (error) {
            if (error.name !== 'AbortError' && state.token) showNotice(error.message || 'Live notifications stopped.', true);
        } finally {
            if (state.notificationStreamController === controller) {
                state.notificationStreamController = null;
                $('#notification-stream-toggle').textContent = 'Start live feed';
            }
        }
    }

    function stopNotificationStream() {
        if (state.notificationStreamController) {
            state.notificationStreamController.abort();
            state.notificationStreamController = null;
            $('#notification-stream-toggle').textContent = 'Start live feed';
        }
    }

    function refreshNotificationsQuietly() {
        if (!state.token) return;
        loadNotifications(false).catch(() => {
            if (state.token) showNotice('Could not refresh notifications. Check your connection and try again.', true);
        });
    }

    document.addEventListener('visibilitychange', () => {
        if (!document.hidden) pollDoctorNotifications();
    });

    async function loadPatientAppointments() {
        renderAppointments(await api('/appointments/me'), 'patient-appointment-results', 'PATIENT');
    }

    async function loadDoctorAppointments() {
        renderAppointments(await api('/appointments/doctor/me'), 'doctor-appointment-results', 'MEDECIN');
    }

    async function loadDoctorDirectory() {
        const form = $('#doctor-search-form');
        const specialty = form.elements.specialty.value.trim();
        const query = new URLSearchParams({ page: '0', size: '20' });
        if (specialty) query.set('specialty', specialty);
        renderDoctors(await api(`/doctors?${query}`));
    }

    async function refreshPatientAvailability() {
        const { doctorId, date } = formObject($('#availability-form'));
        if (!doctorId) {
            showNotice('Choose a doctor before searching for times.', true);
            return;
        }
        $('#booking-form').elements.slotId.value = '';
        $('#booking-form').querySelector('button[type="submit"]').disabled = true;
        $('#selected-slot-label').textContent = 'Select an available time to continue.';
        const requestId = ++state.availabilityRequest;
        $('#slot-results').replaceChildren(textNode('Loading available times…'));
        const slots = await api(`/doctors/${encodeURIComponent(doctorId)}/availability?date=${encodeURIComponent(date)}`);
        if (requestId === state.availabilityRequest) renderSlots(slots, 'slot-results');
    }

    function renderDoctors(page) {
        const results = $('#doctor-results');
        results.replaceChildren();
        const doctors = page && Array.isArray(page.content) ? page.content : Array.isArray(page) ? page : [];
        if (!doctors.length) {
            results.append(textNode('No doctors found for this search.'));
            return;
        }
        doctors.forEach((doctor) => {
            const card = document.createElement('article');
            card.className = 'doctor-card';
            const name = document.createElement('h3');
            name.className = 'doctor-name';
            name.textContent = `Dr. ${[doctor.firstName, doctor.lastName].filter(Boolean).join(' ')}`;
            card.append(name);
            const info = document.createElement('p');
            info.className = 'item-meta';
            info.textContent = doctor.specialty || 'Specialty not listed';
            card.append(info);
            const actions = document.createElement('div');
            actions.className = 'item-actions';
            if (state.role === 'PATIENT') {
                actions.append(makeButton('Choose doctor', 'button button-small button-primary', () => {
                    $('#availability-form').elements.doctorId.value = doctor.id;
                    $('#selected-doctor-label').value = `Dr. ${[doctor.firstName, doctor.lastName].filter(Boolean).join(' ')} · ${doctor.specialty || 'General'}`;
                    $('#availability-form').elements.date.value = $('#availability-form').elements.date.value || localDate();
                    $('#booking-form').elements.doctorId.value = doctor.id;
                    $('#booking-form').elements.slotId.value = '';
                    $('#booking-form').querySelector('button[type="submit"]').disabled = true;
                    $('#selected-slot-label').textContent = 'Select an available time to continue.';
                    $('#slot-results').replaceChildren(textNode('Loading available times…'));
                    $('#availability-form').requestSubmit();
                    $('#availability-form').scrollIntoView({ behavior: 'smooth', block: 'center' });
                }));
            }
            if (state.role === 'ADMIN') {
                actions.append(
                    makeButton('Edit', 'button button-small button-outline', () => editDoctor(doctor)),
                    makeButton('Delete', 'button button-small button-quiet', () => deleteDoctor(doctor.id))
                );
            }
            card.append(actions);
            results.append(card);
        });
        if (page && page.totalPages > 1) {
            const summary = document.createElement('p');
            summary.className = 'muted full-width';
            summary.textContent = `Page ${(page.number || 0) + 1} of ${page.totalPages} · ${page.totalElements} doctors`;
            results.append(summary);
        }
    }

    function makeButton(label, className, action) {
        const button = document.createElement('button');
        button.type = 'button';
        button.className = className;
        button.textContent = label;
        button.addEventListener('click', () => run(action));
        return button;
    }

    function editDoctor(doctor) {
        const form = $('#doctor-form');
        Object.entries(doctor).forEach(([key, value]) => {
            if (form.elements[key]) form.elements[key].value = value == null ? '' : value;
        });
        form.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }

    async function deleteDoctor(id) {
        if (!window.confirm(`Delete doctor ${id}?`)) return;
        await api(`/doctors/${encodeURIComponent(id)}`, { method: 'DELETE' });
        showNotice('Doctor record deleted.');
        $('#doctor-search-form').requestSubmit();
    }

    function renderSlots(slots, listId, doctorName) {
        const list = $(`#${listId}`);
        list.replaceChildren();
        if (!Array.isArray(slots) || !slots.length) {
            list.append(textNode('No availability found for that date.'));
            return;
        }
        slots.forEach((slot) => {
            const item = document.createElement('article');
            item.className = 'item-card';
            const top = document.createElement('div');
            top.className = 'item-card-top';
            const title = document.createElement('h3');
            title.className = 'item-title';
            title.textContent = `${formatTime(slot.startTime)} – ${formatTime(slot.endTime)}`;
            const status = document.createElement('span');
            status.className = 'status';
            status.textContent = slot.status || 'Available';
            top.append(title, status);
            item.append(top);
            const meta = document.createElement('p');
            meta.className = 'item-meta';
            meta.textContent = `${doctorName ? `${doctorName} · ` : ''}${formatDate(slot.startTime)}`;
            item.append(meta);
            if (listId === 'slot-results') {
                const actions = document.createElement('div');
                actions.className = 'item-actions';
                actions.append(makeButton('Select this time', 'button button-small button-primary', () => {
                    $('#booking-form').elements.slotId.value = slot.id;
                    $('#booking-form').elements.doctorId.value = $('#availability-form').elements.doctorId.value;
                    $('#selected-slot-label').textContent = `${formatDate(slot.startTime)} · ${formatTime(slot.startTime)}–${formatTime(slot.endTime)}`;
                    $('#booking-form').querySelector('button[type="submit"]').disabled = false;
                    $('#booking-form').scrollIntoView({ behavior: 'smooth', block: 'center' });
                }));
                item.append(actions);
            }
            list.append(item);
        });
    }

    function formatDate(value) {
        return value ? new Date(value).toLocaleDateString(undefined, { weekday: 'short', month: 'short', day: 'numeric' }) : 'Time not set';
    }

    function formatTime(value) {
        return value ? new Date(value).toLocaleTimeString(undefined, { hour: 'numeric', minute: '2-digit' }) : '';
    }

    function renderAppointments(appointments, listId, role) {
        const list = $(`#${listId}`);
        list.replaceChildren();
        const records = Array.isArray(appointments) ? appointments : appointments ? [appointments] : [];
        if (!records.length) {
            list.append(textNode('No appointments found.'));
            return;
        }
        records.forEach((appointment) => {
            const item = document.createElement('article');
            item.className = 'item-card';
            const top = document.createElement('div');
            top.className = 'item-card-top';
            const title = document.createElement('h3');
            title.className = 'item-title';
            title.textContent = `Appointment ${appointment.id} · ${formatDate(appointment.startTime)} ${formatTime(appointment.startTime)}`;
            const status = document.createElement('span');
            status.className = 'status';
            status.textContent = appointment.status || 'Scheduled';
            top.append(title, status);
            item.append(top);
            const meta = document.createElement('p');
            meta.className = 'item-meta';
            const otherParty = role === 'MEDECIN' ? appointment.patientEmail : `Doctor ${appointment.doctorId}`;
            meta.textContent = `${otherParty || ''}${appointment.reason ? ` · Reason: ${appointment.reason}` : ''}`;
            item.append(meta);
            if (appointment.endTime) {
                const end = document.createElement('p');
                end.className = 'item-meta';
                end.textContent = `Ends ${formatDate(appointment.endTime)} ${formatTime(appointment.endTime)}`;
                item.append(end);
            }
            if (role === 'MEDECIN') {
                const noteForm = document.createElement('form');
                noteForm.className = 'doctor-note-form';
                const noteLabel = document.createElement('label');
                noteLabel.textContent = 'Private clinical note';
                const noteInput = document.createElement('textarea');
                noteInput.name = 'note';
                noteInput.maxLength = 4000;
                noteInput.placeholder = 'Add a private note for the care team';
                noteInput.value = appointment.doctorNote || '';
                noteLabel.append(noteInput);
                const noteButton = document.createElement('button');
                noteButton.type = 'submit';
                noteButton.className = 'button button-small button-secondary';
                noteButton.textContent = 'Save clinical note';
                noteForm.append(noteLabel, noteButton);
                noteForm.addEventListener('submit', (event) => {
                    event.preventDefault();
                    run(async () => {
                        await api(`/appointments/${encodeURIComponent(appointment.id)}/doctor-note`, {
                            method: 'PUT',
                            body: { note: noteInput.value }
                        });
                        showNotice('Private clinical note saved.');
                        await loadDoctorAppointments();
                    });
                });
                item.append(noteForm);
            }
            if (role === 'PATIENT' && appointment.status && appointment.status !== 'CANCELLED') {
                const actions = document.createElement('div');
                actions.className = 'item-actions';
                actions.append(makeButton('Cancel appointment', 'button button-small button-quiet', async () => {
                    await api(`/appointments/${encodeURIComponent(appointment.id)}/cancel`, { method: 'PUT' });
                    showNotice(`Appointment ${appointment.id} cancelled.`);
                    await loadPatientAppointments();
                }));
                item.append(actions);
            }
            list.append(item);
        });
    }

    $('#login-form').addEventListener('submit', (event) => {
        event.preventDefault();
        const data = formObject(event.currentTarget);
        run(async () => {
            const auth = await api('/auth/login', { method: 'POST', body: data });
            setSession(auth.token, auth.role, auth.expiresIn);
            const [, , workspaceReady] = await Promise.all([loadProfile(), loadNotifications(false), loadRoleWorkspace()]);
            showNotice(workspaceReady === false
                ? 'Signed in, but an administrator must link your doctor profile before you can manage your practice.'
                : 'You are signed in. Your workspace is ready.');
        });
    });

    $('#register-form').addEventListener('submit', (event) => {
        event.preventDefault();
        const form = event.currentTarget;
        run(async () => {
            await api('/auth/register', { method: 'POST', body: formObject(form) });
            form.reset();
            showNotice('Account created. Sign in to open your workspace.');
            $('#login-form').elements.email.focus();
        });
    });

    $('#logout-button').addEventListener('click', () => {
        clearSession();
        showNotice('You have signed out.');
    });

    $('#refresh-all').addEventListener('click', () => run(async () => {
        const [, , workspaceReady] = await Promise.all([loadProfile(), loadNotifications(false), loadRoleWorkspace()]);
        showNotice(workspaceReady === false
            ? 'Your account still needs an administrator to link its doctor profile.'
            : 'Your workspace is up to date.');
    }));

    $('#notification-stream-toggle').addEventListener('click', () => {
        if (state.notificationStreamController) {
            stopNotificationStream();
        } else {
            clearNotice();
            startNotificationStream();
        }
    });
    $('#all-notifications-form').addEventListener('submit', (event) => {
        event.preventDefault();
        run(() => loadNotifications(true));
    });

    $('#doctor-search-form').addEventListener('submit', (event) => {
        event.preventDefault();
        run(loadDoctorDirectory);
    });

    $('#doctor-form').addEventListener('submit', (event) => {
        event.preventDefault();
        const form = event.currentTarget;
        const data = formObject(form);
        const id = data.id;
        delete data.id;
        data.userId = Number(data.userId);
        run(async () => {
            await api(id ? `/doctors/${encodeURIComponent(id)}` : '/doctors', {
                method: id ? 'PUT' : 'POST', body: data
            });
            form.reset();
            showNotice(`Doctor record ${id ? 'updated' : 'created'}.`);
            $('#doctor-search-form').requestSubmit();
        });
    });

    $('#doctor-form-reset').addEventListener('click', () => $('#doctor-form').reset());

    $('#availability-form').addEventListener('submit', (event) => {
        event.preventDefault();
        run(refreshPatientAvailability);
    });

    $('#doctor-availability-form').addEventListener('submit', (event) => {
        event.preventDefault();
        if (!state.doctor) {
            showNotice('Your doctor profile is not available yet.', true);
            return;
        }
        const { date } = formObject(event.currentTarget);
        run(async () => renderSlots(
            await api(`/doctors/${encodeURIComponent(state.doctor.id)}/availability?date=${encodeURIComponent(date)}`),
            'doctor-slot-results',
            `Dr. ${state.doctor.firstName} ${state.doctor.lastName}`
        ));
    });

    $('#slot-form').addEventListener('submit', (event) => {
        event.preventDefault();
        const data = formObject(event.currentTarget);
        const doctorId = data.doctorId;
        if (!state.doctor || !doctorId || String(state.doctor.id) !== doctorId) {
            showNotice('A linked doctor profile is required before creating availability.', true);
            return;
        }
        delete data.doctorId;
        run(async () => {
            await api(`/doctors/${encodeURIComponent(doctorId)}/slots`, { method: 'POST', body: data });
            showNotice('Your availability was added.');
            $('#doctor-availability-form').elements.date.value = data.startTime.slice(0, 10);
            $('#doctor-availability-form').requestSubmit();
        });
    });

    $('#booking-form').addEventListener('submit', (event) => {
        event.preventDefault();
        const data = formObject(event.currentTarget);
        data.doctorId = Number(data.doctorId);
        data.slotId = Number(data.slotId);
        if (!data.reason.trim()) delete data.reason;
        run(async () => {
            let appointment;
            try {
                appointment = await api('/appointments', { method: 'POST', body: data });
            } catch (error) {
                if (error.status !== 409) throw error;
                try {
                    await refreshPatientAvailability();
                } catch (refreshError) {
                    showNotice(`That time is no longer available. Could not refresh the schedule: ${refreshError.message}`, true);
                    return;
                }
                showNotice('That time is no longer available. Choose another available time.', true);
                return;
            }
            showNotice(`Appointment ${appointment.id} booked.`);
            await loadPatientAppointments();
            $('#booking-form').reset();
            $('#booking-form').querySelector('button[type="submit"]').disabled = true;
            $('#selected-slot-label').textContent = 'Select an available time to continue.';
            $('#slot-results').replaceChildren(textNode('Choose a doctor and date to see available times.'));
            refreshNotificationsQuietly();
        });
    });

    $('#doctor-appointments-refresh').addEventListener('click', () => run(loadDoctorAppointments));

    const existingToken = localStorage.getItem(TOKEN_KEY);
    const existingExpiry = Number(localStorage.getItem(EXPIRY_KEY) || 0);
    if (existingToken && existingExpiry > Date.now()) {
        state.token = existingToken;
        state.role = localStorage.getItem(ROLE_KEY);
        renderSession();
        run(async () => {
            await Promise.all([loadProfile(), loadNotifications(false), loadRoleWorkspace()]);
        });
    } else if (existingToken) {
        clearSession();
    } else {
        renderSession();
    }
}());
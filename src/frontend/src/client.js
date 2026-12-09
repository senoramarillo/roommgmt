import "unfetch/polyfill";

const JSON_HEADERS = {
    "Content-Type": "application/json"
};

// Same origin as the page: the session cookie and the CSRF cookie only work that way.
// During development Vite proxies the API paths to the backend (see vite.config.js).
const CSRF_COOKIE = "XSRF-TOKEN";
const CSRF_HEADER = "X-XSRF-TOKEN";

const readCookie = name => document.cookie
    .split("; ")
    .find(entry => entry.startsWith(`${name}=`))
    ?.slice(name.length + 1);

const hasJsonBody = response => response.headers.get("content-type")?.includes("application/json");

const parseResponse = async response => {
    if (!response.ok) {
        const payload = hasJsonBody(response) ? await response.json() : null;
        const error = new Error(payload?.message || response.statusText);
        error.response = response;
        error.payload = payload;
        throw error;
    }

    if (!hasJsonBody(response)) {
        const bodyText = await response.text();

        if (!bodyText.trim()) {
            return null;
        }

        const error = new Error(`Expected JSON response from ${response.url}`);
        error.payload = {message: "The frontend did not receive JSON from the backend API."};
        throw error;
    }

    if (response.status === 204) {
        return null;
    }

    return response.json();
};

const isStateChanging = method => method && !["GET", "HEAD", "OPTIONS"].includes(method.toUpperCase());

const request = (url, options = {}) => {
    const headers = {...options.headers};
    const csrfToken = readCookie(CSRF_COOKIE);

    if (isStateChanging(options.method) && csrfToken) {
        headers[CSRF_HEADER] = decodeURIComponent(csrfToken);
    }

    return fetch(url, {...options, headers, credentials: "same-origin"}).then(parseResponse);
};

export const isUnauthorized = error => error?.response?.status === 401;

/**
 * @returns the signed-in user ({username, displayName, roles}) or null when nobody is signed in
 */
export const getCurrentUser = () => request("/me").catch(error => {
    if (isUnauthorized(error)) {
        return null;
    }
    throw error;
});

/**
 * @returns {{method: "form" | "oidc", url: string}} how users sign in on this server
 */
export const getSignInOptions = () => request("/auth/options");

/**
 * Signs in with username and password (login form mode). Rejects with a 401 error for wrong credentials.
 */
export const signInWithPassword = (url, username, password) =>
    request(url, {
        method: "POST",
        headers: {"Content-Type": "application/x-www-form-urlencoded"},
        body: new URLSearchParams({username, password})
    });

/**
 * Sends the browser to the identity provider (single sign-on mode).
 */
export const redirectToSignIn = url => {
    window.location.assign(url);
};

/**
 * Logout has to be a real form submission: with single sign-on the backend answers with a redirect
 * to the identity provider, which a fetch call could not follow.
 */
export const signOut = () => {
    const form = document.createElement("form");
    form.method = "POST";
    form.action = "/logout";

    const csrfField = document.createElement("input");
    csrfField.type = "hidden";
    csrfField.name = "_csrf";
    csrfField.value = decodeURIComponent(readCookie(CSRF_COOKIE) ?? "");
    form.appendChild(csrfField);

    document.body.appendChild(form);
    form.submit();
};

export const getAllBuildings = () => request("/buildings");

export const getBuildingFloorMaps = buildingNumber =>
    request(`/buildings/${buildingNumber}/maps`);

export const addNewBuilding = building =>
    request("/buildings", {
        method: "POST",
        headers: JSON_HEADERS,
        body: JSON.stringify(building)
    });

export const updateBuilding = (buildingNumber, building) =>
    request(`/buildings/${encodeURIComponent(buildingNumber)}`, {
        method: "PUT",
        headers: JSON_HEADERS,
        body: JSON.stringify(building)
    });

export const deleteBuilding = buildingNumber =>
    request(`/buildings/${encodeURIComponent(buildingNumber)}`, {
        method: "DELETE"
    });

export const getAllRooms = () => request("/rooms");

export const addNewRoom = (buildingNumber, room) =>
    request(`/buildings/${buildingNumber}/rooms`, {
        method: "POST",
        headers: JSON_HEADERS,
        body: JSON.stringify(room)
    });

export const updateRoom = (buildingNumber, roomNumber, room) =>
    request(`/buildings/${buildingNumber}/rooms/${roomNumber}`, {
        method: "PUT",
        headers: JSON_HEADERS,
        body: JSON.stringify(room)
    });

export const deleteRoom = (buildingNumber, roomNumber) =>
    request(`/buildings/${buildingNumber}/rooms/${roomNumber}`, {
        method: "DELETE"
    });

export const getAllMeetings = filters => {
    const search = new URLSearchParams();

    if (filters?.start) {
        search.set("start", filters.start);
    }
    if (filters?.end) {
        search.set("end", filters.end);
    }
    if (filters?.buildingNumber) {
        search.set("building-number", filters.buildingNumber);
    }
    if (filters?.roomNumber) {
        search.set("room-number", filters.roomNumber);
    }

    const queryString = search.toString();
    return request(queryString ? `/meetings?${queryString}` : "/meetings");
};

export const addNewMeeting = meeting =>
    request("/meetings", {
        method: "POST",
        headers: JSON_HEADERS,
        body: JSON.stringify(meeting)
    });

export const updateMeeting = (meetingId, meeting) =>
    request(`/meetings/${meetingId}`, {
        method: "PUT",
        headers: JSON_HEADERS,
        body: JSON.stringify(meeting)
    });

export const deleteMeeting = meetingId =>
    request(`/meetings/${meetingId}`, {
        method: "DELETE"
    });

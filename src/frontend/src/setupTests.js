import "@testing-library/jest-dom/vitest";

// antd relies on browser APIs that jsdom does not provide.
if (!window.matchMedia) {
    window.matchMedia = query => ({
        matches: false,
        media: query,
        onchange: null,
        addListener: () => undefined,
        removeListener: () => undefined,
        addEventListener: () => undefined,
        removeEventListener: () => undefined,
        dispatchEvent: () => false
    });
}

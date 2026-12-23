const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { test } = require('node:test');
const { JSDOM } = require('jsdom');

const root = path.join(__dirname, '..');
const script = fs.readFileSync(path.join(root, 'app.js'), 'utf8');

const departments = { departments: [{ departmentId: 1, displayName: 'Paintings' }, { departmentId: 2, displayName: 'Arms' }] };

function item(id, changes) {
    return { objectID: id, title: `Item ${id}`, objectName: 'Vase', primaryImageSmall: '', primaryImage: '', ...changes };
}

/**
 * Opens a page with a simulated museum API. `answer` gets the requested URL and returns the JSON to answer with,
 * a status code, or undefined for a network failure.
 */
function openPage(address, answer) {
    const file = address.split('?')[0];
    const dom = new JSDOM(fs.readFileSync(path.join(root, file), 'utf8'), {
        url: `https://museum.test/${address}`,
        runScripts: 'outside-only',
    });
    const { window } = dom;
    const requests = [];
    window.console.error = () => {};
    // Waits before repeating a request are skipped.
    window.setTimeout = callback => setTimeout(callback, 0);
    window.fetch = async url => {
        requests.push(url);
        const result = url.endsWith('/departments') ? departments : answer(new URL(url));
        if (result === undefined) {
            throw new TypeError('Failed to fetch');
        }
        const status = typeof result === 'number' ? result : 200;
        return { ok: status === 200, status, json: async () => result };
    };
    window.eval(script);
    return { window, document: window.document, requests };
}

async function waitFor(condition) {
    for (let i = 0; i < 200; i++) {
        if (condition()) {
            return;
        }
        await new Promise(resolve => setTimeout(resolve, 5));
    }
    assert.fail(`Timed out waiting for ${condition}`);
}

const text = (document, id) => document.getElementById(id).textContent;
const loaded = document => waitFor(() => text(document, 'status') !== 'Loading...');
const titles = document => [...document.querySelectorAll('.card-title')].map(title => title.textContent);

/** An API with one department of 25 items, numbered from 1. */
function collection(url) {
    if (url.pathname.endsWith('/objects')) {
        return { total: 25, objectIDs: Array.from({ length: 25 }, (_, i) => i + 1) };
    }
    return item(Number(url.pathname.split('/').pop()));
}

test('every page lists the departments and has a search form', async () => {
    for (const page of ['index.html', 'items.html', 'item.html']) {
        const { document } = openPage(page, collection);
        const dropdown = document.getElementById('departmentDropdown');
        await waitFor(() => dropdown.options.length === 3);
        assert.equal(dropdown.options[2].textContent, 'Arms');
        const form = document.getElementById('searchBar').form;
        assert.equal(form.getAttribute('action'), 'items.html');
        assert.equal(form.elements.search.id, 'searchBar');
    }
});

test('shows a department ten items at a time', async () => {
    const { window, document } = openPage('items.html?departmentId=1', collection);
    await loaded(document);
    assert.deepEqual(titles(document), Array.from({ length: 10 }, (_, i) => `Item ${i + 1}`));
    assert.equal(document.getElementById('previousPage').disabled, true);

    for (const page of [2, 3]) {
        document.getElementById('nextPage').click();
        await loaded(document);
        assert.equal(text(document, 'pageNumber'), String(page));
    }
    assert.equal(titles(document).length, 5);
    assert.equal(document.getElementById('nextPage').disabled, true);
    assert.equal(window.location.search, '?departmentId=1&page=3');

    document.getElementById('previousPage').click();
    await loaded(document);
    assert.equal(titles(document)[0], 'Item 11');
});

test('opens the page number from the address', async () => {
    const { document } = openPage('items.html?departmentId=1&page=2', collection);
    await loaded(document);

    assert.equal(titles(document)[0], 'Item 11');
    assert.equal(document.getElementById('previousPage').disabled, false);
});

test('sends the search text and page to the API', async () => {
    const { document, requests } = openPage('items.html?search=caf%C3%A9+%26+tea&page=2', url =>
        url.pathname.endsWith('/search') ? { total: 11, objectIDs: [7] } : item(7));
    await loaded(document);

    const params = new URL(requests.find(url => url.includes('/search?'))).searchParams;
    assert.deepEqual([params.get('q'), params.get('offset'), params.get('limit')], ['café & tea', '10', '10']);
    assert.deepEqual(titles(document), ['Item 7']);
    assert.equal(document.getElementById('searchBar').value, 'café & tea');
    assert.equal(document.getElementById('nextPage').disabled, true);
});

test('shows a message when nothing is found or selected', async () => {
    const search = openPage('items.html?search=zzz', () => ({ total: 0, objectIDs: null }));
    await loaded(search.document);
    assert.equal(text(search.document, 'status'), 'No items found.');

    for (const address of ['items.html', 'items.html?search=+', 'items.html?departmentId=abc']) {
        const { document } = openPage(address, collection);
        assert.equal(text(document, 'status'), 'Choose a department or search for an item.');
    }
    for (const address of ['item.html', 'item.html?itemId=../departments']) {
        const { document } = openPage(address, collection);
        assert.equal(text(document, 'status'), 'No item selected.');
    }
});

test('leaves out items without a public record but reports other failures', async () => {
    const missing = openPage('items.html?departmentId=1', url =>
        url.pathname.endsWith('/objects/2') ? 404 : collection(url));
    await loaded(missing.document);
    assert.equal(titles(missing.document).length, 9);
    assert.equal(text(missing.document, 'status'), '');

    const broken = openPage('items.html?departmentId=1', url =>
        url.pathname.endsWith('/objects/2') ? 500 : collection(url));
    await loaded(broken.document);
    assert.equal(titles(broken.document).length, 9);
    assert.match(text(broken.document, 'status'), /Some items could not be loaded \(1\)/);
});

test('repeats a failed request once', async () => {
    let attempts = 0;
    const { document } = openPage('item.html?itemId=5', () => (++attempts === 1 ? undefined : item(5)));
    await loaded(document);

    assert.equal(attempts, 2);
    assert.equal(document.querySelector('#itemDetails h2').textContent, 'Item 5');
});

test('shows an error when the API is unavailable', async () => {
    for (const address of ['items.html?departmentId=1', 'item.html?itemId=5']) {
        const { document } = openPage(address, () => undefined);
        await loaded(document);
        assert.match(text(document, 'status'), /could not be loaded/);
    }
    const { document } = openPage('item.html?itemId=5', () => 404);
    await loaded(document);
    assert.equal(text(document, 'status'), 'This item does not exist or has no public record.');
});

test('never treats text from the API as HTML', async () => {
    const title = '<img src=x onerror=alert(1)>';
    const { document } = openPage('item.html?itemId=5', () => item(5, { title, primaryImage: 'https://images.test/5.jpg' }));
    await loaded(document);

    assert.equal(document.querySelector('#itemDetails h2').textContent, title);
    assert.equal(document.querySelectorAll('#itemDetails img').length, 1);
    assert.equal(document.querySelector('#itemDetails img').alt, title);
});

const API_URL = 'https://collectionapi.metmuseum.org/public/collection/v1';
// The v1 search endpoint was retired in October 2026. Its replacement returns results page by page.
const SEARCH_URL = 'https://collectionapi.metmuseum.org/public/collection/v1.1/search';
const ITEMS_PER_PAGE = 10;
const RETRY_DELAY_MILLIS = 1000;

const urlParams = new URLSearchParams(window.location.search);

// --- API ---

class NotFoundError extends Error {}

async function fetchOnce(url) {
    const response = await fetch(url);
    if (response.status === 404) {
        throw new NotFoundError(`Nothing found at ${url}`);
    }
    if (!response.ok) {
        throw new Error(`The museum API responded with status ${response.status}`);
    }
    return response.json();
}

/** The API sometimes refuses a request when many are sent at once, so a failed request is repeated once. */
async function fetchJson(url) {
    try {
        return await fetchOnce(url);
    } catch (error) {
        if (error instanceof NotFoundError) {
            throw error;
        }
        await new Promise(resolve => setTimeout(resolve, RETRY_DELAY_MILLIS));
        return fetchOnce(url);
    }
}

function fetchItem(id) {
    return fetchJson(`${API_URL}/objects/${id}`);
}

/** IDs come from the address of the page, which anyone can change. */
function isId(value) {
    return /^\d+$/.test(value);
}

/** Returns a function that loads the item IDs of one page and the total number of items. */
function searchSource(query) {
    return async page => {
        const params = new URLSearchParams({
            q: query,
            offset: (page - 1) * ITEMS_PER_PAGE,
            limit: ITEMS_PER_PAGE,
        });
        const data = await fetchJson(`${SEARCH_URL}?${params}`);
        return { ids: data.objectIDs ?? [], total: data.total };
    };
}

/** Same as searchSource, but the API returns all IDs of a department at once, so they are kept. */
function departmentSource(departmentId) {
    let allIds;
    return async page => {
        if (!allIds) {
            const data = await fetchJson(`${API_URL}/objects?${new URLSearchParams({ departmentIds: departmentId })}`);
            allIds = data.objectIDs ?? [];
        }
        const start = (page - 1) * ITEMS_PER_PAGE;
        return { ids: allIds.slice(start, start + ITEMS_PER_PAGE), total: allIds.length };
    };
}

// --- Page elements ---

/** Creates an element. Text from the API is only ever set as text, never parsed as HTML. */
function createElement(tag, className, text) {
    const element = document.createElement(tag);
    element.className = className;
    if (text !== undefined) {
        element.textContent = text;
    }
    return element;
}

function createImage(url, title, className) {
    if (!url) {
        return createElement('div', `${className} missing-image`, 'No image available');
    }
    const image = createElement('img', className);
    image.src = url;
    image.alt = title;
    return image;
}

function createItemCard(item) {
    const link = createElement('a', 'btn btn-primary', 'View Details');
    link.href = `item.html?${new URLSearchParams({ itemId: item.objectID })}`;

    const body = createElement('div', 'card-body');
    body.append(
        createElement('h5', 'card-title', item.title || 'Untitled'),
        createElement('p', 'card-text', item.objectName || 'No description available'),
        link,
    );

    const card = createElement('div', 'card');
    card.append(createImage(item.primaryImageSmall, item.title, 'card-img-top cropped-image'), body);

    const column = createElement('div', 'col-md-4 mb-4');
    column.append(card);
    return column;
}

function showStatus(message) {
    document.getElementById('status').textContent = message;
}

function showError(error) {
    console.error(error);
    showStatus('The museum data could not be loaded. Please try again later.');
}

// --- Pages ---

async function initNavigation() {
    const dropdown = document.getElementById('departmentDropdown');
    dropdown.addEventListener('change', () => {
        window.location.href = `items.html?${new URLSearchParams({ departmentId: dropdown.value })}`;
    });

    // The search form needs no script: the browser opens items.html?search=...
    document.getElementById('searchBar').value = urlParams.get('search') ?? '';

    try {
        const { departments } = await fetchJson(`${API_URL}/departments`);
        departments.forEach(({ departmentId, displayName }) => {
            dropdown.add(new Option(displayName, departmentId));
        });
        if (urlParams.has('departmentId')) {
            dropdown.value = urlParams.get('departmentId');
        }
    } catch (error) {
        console.error(error);
        dropdown.options[0].textContent = 'Departments unavailable';
    }
}

/** Keeps the page number in the address, so that going back from an item returns to the same page. */
function rememberPage(page) {
    urlParams.set('page', page);
    history.replaceState(null, '', `?${urlParams}`);
}

function initItemsPage() {
    const query = urlParams.get('search')?.trim();
    const departmentId = urlParams.get('departmentId');
    if (!query && !isId(departmentId)) {
        showStatus('Choose a department or search for an item.');
        return;
    }

    const loadIds = query ? searchSource(query) : departmentSource(departmentId);
    const itemsList = document.getElementById('itemsList');
    const previousButton = document.getElementById('previousPage');
    const nextButton = document.getElementById('nextPage');
    let currentPage = Math.max(1, Number.parseInt(urlParams.get('page'), 10) || 1);

    async function showPage(page) {
        // Both buttons stay disabled while loading, so two pages can never load at the same time.
        previousButton.disabled = true;
        nextButton.disabled = true;
        itemsList.replaceChildren();
        showStatus('Loading...');

        try {
            const { ids, total } = await loadIds(page);
            const results = await Promise.allSettled(ids.map(fetchItem));
            const items = results.filter(result => result.status === 'fulfilled').map(result => result.value);
            // Some listed items have no public record. Those are left out, but other failures are reported.
            const failures = results.filter(result =>
                result.status === 'rejected' && !(result.reason instanceof NotFoundError));
            if (failures.length > 0 && items.length === 0) {
                throw failures[0].reason;
            }

            itemsList.append(...items.map(createItemCard));
            showStatus(describeResult(items.length, failures.length, total));
            currentPage = page;
            rememberPage(page);
            nextButton.disabled = page * ITEMS_PER_PAGE >= total;
        } catch (error) {
            showError(error);
            nextButton.disabled = page === currentPage;
        }
        document.getElementById('pageNumber').textContent = currentPage;
        previousButton.disabled = currentPage === 1;
    }

    previousButton.addEventListener('click', () => showPage(currentPage - 1));
    nextButton.addEventListener('click', () => showPage(currentPage + 1));
    showPage(currentPage);
}

function describeResult(itemCount, failureCount, total) {
    if (total === 0) {
        return 'No items found.';
    }
    if (failureCount > 0) {
        return `Some items could not be loaded (${failureCount}). Reload the page to try again.`;
    }
    return itemCount === 0 ? 'There is nothing to show on this page.' : '';
}

async function initItemPage() {
    const itemId = urlParams.get('itemId');
    if (!isId(itemId)) {
        showStatus('No item selected.');
        return;
    }
    showStatus('Loading...');
    try {
        const item = await fetchItem(itemId);
        document.getElementById('itemDetails').append(
            createElement('h2', '', item.title || 'Untitled'),
            createImage(item.primaryImage, item.title, 'img-fluid details-image'),
            createElement('p', 'mt-3', item.objectName || 'No description available'),
        );
        document.title = `${item.title || 'Untitled'} - MET Museum`;
        showStatus('');
    } catch (error) {
        if (error instanceof NotFoundError) {
            showStatus('This item does not exist or has no public record.');
        } else {
            showError(error);
        }
    }
}

initNavigation();
if (document.body.dataset.page === 'items') {
    initItemsPage();
} else if (document.body.dataset.page === 'item') {
    initItemPage();
}

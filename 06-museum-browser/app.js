const API_URL = 'https://collectionapi.metmuseum.org/public/collection/v1';
// The v1 search endpoint was retired in October 2026. Its replacement returns results page by page.
const SEARCH_URL = 'https://collectionapi.metmuseum.org/public/collection/v1.1/search';
const ITEMS_PER_PAGE = 10;

const urlParams = new URLSearchParams(window.location.search);

// --- API ---

async function fetchJson(url) {
    const response = await fetch(url);
    if (!response.ok) {
        throw new Error(`The museum API responded with status ${response.status}`);
    }
    return response.json();
}

function fetchItem(id) {
    return fetchJson(`${API_URL}/objects/${encodeURIComponent(id)}`);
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

    const searchBar = document.getElementById('searchBar');
    searchBar.value = urlParams.get('search') ?? '';
    searchBar.addEventListener('keydown', event => {
        const query = searchBar.value.trim();
        if (event.key === 'Enter' && query) {
            window.location.href = `items.html?${new URLSearchParams({ search: query })}`;
        }
    });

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

function initItemsPage() {
    const query = urlParams.get('search');
    const departmentId = urlParams.get('departmentId');
    if (!query && !departmentId) {
        showStatus('Choose a department or search for an item.');
        return;
    }

    const loadIds = query ? searchSource(query) : departmentSource(departmentId);
    const itemsList = document.getElementById('itemsList');
    const previousButton = document.getElementById('previousPage');
    const nextButton = document.getElementById('nextPage');
    let currentPage = 1;

    async function showPage(page) {
        // Both buttons stay disabled while loading, so two pages can never load at the same time.
        previousButton.disabled = true;
        nextButton.disabled = true;
        itemsList.replaceChildren();
        showStatus('Loading...');

        try {
            const { ids, total } = await loadIds(page);
            const results = await Promise.allSettled(ids.map(fetchItem));
            // Some listed items have no public record, so items that fail to load are left out.
            const items = results.filter(result => result.status === 'fulfilled').map(result => result.value);
            if (ids.length > 0 && items.length === 0) {
                throw new Error('None of the items could be loaded');
            }

            itemsList.append(...items.map(createItemCard));
            showStatus(total === 0 ? 'No items found.' : '');
            currentPage = page;
            document.getElementById('pageNumber').textContent = page;
            nextButton.disabled = page * ITEMS_PER_PAGE >= total;
        } catch (error) {
            showError(error);
            nextButton.disabled = page === currentPage;
        }
        previousButton.disabled = currentPage === 1;
    }

    previousButton.addEventListener('click', () => showPage(currentPage - 1));
    nextButton.addEventListener('click', () => showPage(currentPage + 1));
    showPage(currentPage);
}

async function initItemPage() {
    const itemId = urlParams.get('itemId');
    if (!itemId) {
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
        showStatus('');
    } catch (error) {
        showError(error);
    }
}

initNavigation();
if (document.body.dataset.page === 'items') {
    initItemsPage();
} else if (document.body.dataset.page === 'item') {
    initItemPage();
}

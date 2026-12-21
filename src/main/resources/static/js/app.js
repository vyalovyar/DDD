const $ = (id) => document.getElementById(id);

let currentPurchaseId = null;
let currentOrderId = null;
let currentCountId = null;
let currentBatchProductId = null;
let currentBatchPage = 0;
let currentMovementPage = 0;
let currentPurchasePage = 0;
let currentOrdersPage = 0;

async function api(url, options = {}) {
    const response = await fetch(url, {
        ...options,
        headers: {
            ...(options.body ? { 'Content-Type': 'application/json' } : {}),
            ...(options.headers || {})
        }
    });

    const text = await response.text();
    let body = null;

    try {
        body = text ? JSON.parse(text) : null;
    } catch {
        body = text;
    }

    if (!response.ok) {
        throw new Error(body?.error || body?.message || `Ошибка HTTP ${response.status}`);
    }

    return body;
}

function toast(message, error = false) {
    const node = $('toast');

    node.textContent = message;
    node.style.background = error ? '#8f3535' : '#1f2b24';
    node.classList.add('show');

    clearTimeout(window.toastTimer);
    window.toastTimer = setTimeout(() => node.classList.remove('show'), 3200);

}

function setLocalFieldError(input, message) {
    if (!input) return;
    input.setAttribute('aria-invalid', 'true');

    const holder = input.closest('.field')
        || input.closest('.count-line')
        || input.closest('.inline-field')
        || input.parentElement;

    let error = holder.querySelector('.ux-field-error');
    if (!error) {
        error = document.createElement('small');
        error.className = 'ux-field-error';
        holder.appendChild(error);
    }
    error.textContent = message;
}

function clearLocalFieldError(input) {
    if (!input) return;
    input.removeAttribute('aria-invalid');

    const holder = input.closest('.field')
        || input.closest('.count-line')
        || input.closest('.inline-field')
        || input.parentElement;
    holder.querySelector('.ux-field-error')?.remove();
}

function renderPagination(containerId, page, totalPages, onPageChange) {
    const container = $(containerId);
    if (!container) return;

    if (totalPages <= 1) {
        container.innerHTML = '';
        return;
    }

    container.innerHTML = `
        <button class="button button-light button-small" data-page-action="previous"
            ${page === 0 ? 'disabled' : ''}>Назад</button>
        <span>Страница ${page + 1} из ${totalPages}</span>
        <button class="button button-light button-small" data-page-action="next"
            ${page + 1 >= totalPages ? 'disabled' : ''}>Вперёд</button>
    `;

    container.querySelector('[data-page-action="previous"]')
        ?.addEventListener('click', () => onPageChange(page - 1));
    container.querySelector('[data-page-action="next"]')
        ?.addEventListener('click', () => onPageChange(page + 1));
}

function pagedContent(result) {
    return Array.isArray(result) ? result : (result?.content || []);
}

function pagedMeta(result, fallbackLength = 0) {
    if (!Array.isArray(result) && result) {
        return {
            page: result.page || 0,
            totalElements: result.totalElements ?? 0,
            totalPages: result.totalPages || 0
        };
    }
    return {
        page: 0,
        totalElements: fallbackLength,
        totalPages: fallbackLength > 0 ? 1 : 0
    };
}

function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, ch => ({
        '&': '&amp;',
        '<': '&lt;',
        '>': '&gt;',
        '"': '&quot;',
        "'": '&#39;'
    }[ch]));
}

function money(value) {
    return new Intl.NumberFormat('ru-RU', {
        style: 'currency',
        currency: 'RUB'
    }).format(Number(value || 0));
}

function statusClass(status) {
    if (['ACCEPTED', 'COMPLETED', 'READY'].includes(status)) return 'active';

    if ([
        'SUBMITTED',
        'CONFIRMED',
        'SHIPPED',
        'ARRIVED',
        'PREPARING',
        'IN_PROGRESS'
    ].includes(status)) return 'warning';

    if (['REJECTED', 'RETURNED', 'CANCELLED'].includes(status)) return 'danger';

    return '';
}

function statusLabel(status) {
    const labels = {
        DRAFT: 'Черновик',
        SUBMITTED: 'Отправлен',
        CONFIRMED: 'Подтверждён',
        REJECTED: 'Отклонён',
        SHIPPED: 'Отгружен',
        ARRIVED: 'Прибыл',
        ACCEPTED: 'Принят',
        RETURNED: 'Возвращён',
        PREPARING: 'Готовится',
        READY: 'Готов',
        COMPLETED: 'Выдан',
        CANCELLED: 'Отменён',
        IN_PROGRESS: 'В процессе'
    };

    return labels[status] || status || '—';
}

/* =========================
   Загрузка справочников
   ========================= */

async function loadCatalogs() {
    const [suppliers, products, menu] = await Promise.all([
        api('/api/purchasing/suppliers'),
        api('/api/purchasing/products'),
        api('/api/orders/menu')
    ]);

    $('purchase-supplier').innerHTML = suppliers
        .map(x => `<option value="${x.id}">${escapeHtml(x.name)}</option>`)
        .join('');

    const productOptions = products
        .map(x => `<option value="${x.id}">${escapeHtml(x.name)} (${escapeHtml(x.unit)})</option>`)
        .join('');

    ['purchase-product', 'consume-product'].forEach(id => {
        $(id).innerHTML = productOptions;
    });

    $('order-product').innerHTML = menu
        .map(item => `<option value="${item.id}">${escapeHtml(item.name)} — ${money(item.price)}</option>`)
        .join('');
}

async function loadHealth() {
    try {
        await api('/api/health');
        const serverState = $('server-state');
        if (serverState) serverState.textContent = 'Доступен';
    } catch {
        const serverState = $('server-state');
        if (serverState) serverState.textContent = 'Недоступен';
    }
}

async function loadSummary() {
    try {
        const [purchases, stock, kitchen, critical] = await Promise.all([
            api('/api/purchasing/orders'),
            api('/api/inventory/stock'),
            api('/api/orders/kitchen-board'),
            api('/api/inventory/critical-stock')
        ]);

        $('summary-purchases').textContent = pagedMeta(purchases, pagedContent(purchases).length).totalElements;
        $('summary-stock').textContent = stock.length;
        $('summary-orders').textContent = kitchen.length;
        $('summary-critical').textContent = critical.length;
    } catch (e) {
        toast(e.message, true);
    }
}

/* =========================
   Закупки
   ========================= */

async function createPurchase() {
    const order = await api('/api/purchasing/orders', {
        method: 'POST',
        body: JSON.stringify({
            supplierId: $('purchase-supplier').value
        })
    });

    currentPurchaseId = order.id;
    $('purchase-id').value = order.id;

    renderPurchase(order);
    await loadPurchases();

    toast('Черновик закупки создан.');
}

async function loadPurchase(id = $('purchase-id').value.trim()) {
    if (!id) {
        throw new Error('Укажите ID закупки.');
    }

    const order = await api(`/api/purchasing/orders/${id}`);

    currentPurchaseId = order.id;
    $('purchase-id').value = order.id;

    renderPurchase(order);

    return order;
}

function renderPurchase(order) {
    $('purchase-status').textContent = statusLabel(order.status);
    $('purchase-status').className = `status-pill ${statusClass(order.status)}`;

    $('purchase-meta').textContent =
        `Заказ ${order.id} · ${order.supplierName} · ${new Date(order.createdAt).toLocaleString('ru-RU')}`;

    $('purchase-lines').innerHTML = order.lines.length
        ? order.lines.map(line => `
            <tr>
                <td>${escapeHtml(line.productName)}</td>
                <td>${line.quantity}</td>
                <td>${escapeHtml(line.unit)}</td>
                <td>
                    ${order.status === 'DRAFT'
            ? `<button class="button button-danger button-small"
                            data-remove-purchase-line="${line.productId}">Удалить</button>`
            : ''}
                </td>
            </tr>
        `).join('')
        : '<tr><td colspan="4" class="empty">В закупке пока нет позиций</td></tr>';

    $('purchase-delivery-lines').innerHTML = (order.deliveryLines || [])
        .map(line => `
            <div class="delivery-item">
                ${escapeHtml(line.productName)}
                · ${line.deliveredQuantity} ${escapeHtml(line.unit)}
                · проверка: ${escapeHtml(line.inspectionResult)}
                · годен до: ${escapeHtml(line.expirationDate || 'не указан')}
            </div>
        `).join('');

    document.querySelectorAll('[data-remove-purchase-line]').forEach(button => {
        button.addEventListener('click', async () => {
            if (!confirm('Удалить продукт из черновика закупки?')) return;

            try {
                const updated = await api(
                    `/api/purchasing/orders/${currentPurchaseId}/lines/${button.dataset.removePurchaseLine}`,
                    { method: 'DELETE' }
                );

                renderPurchase(updated);
                toast('Позиция удалена из закупки.');
            } catch (e) {
                toast(e.message, true);
            }
        });
    });
}

async function addPurchaseLine() {
    if (!currentPurchaseId) {
        throw new Error('Сначала создайте или откройте закупку.');
    }

    const order = await api(`/api/purchasing/orders/${currentPurchaseId}/lines`, {
        method: 'POST',
        body: JSON.stringify({
            productId: $('purchase-product').value,
            quantity: Number($('purchase-quantity').value)
        })
    });

    renderPurchase(order);
    toast('Позиция добавлена в закупку.');
}

async function purchaseAction(action) {
    if (!currentPurchaseId) {
        throw new Error('Сначала создайте или откройте закупку.');
    }

    const order = await api(`/api/purchasing/orders/${currentPurchaseId}/${action}`, {
        method: 'POST'
    });

    renderPurchase(order);
    await loadPurchases();

    toast(`Статус закупки: ${statusLabel(order.status)}.`);
}

async function inspectPurchase(accepted) {
    if (!currentPurchaseId) {
        throw new Error('Сначала откройте закупку.');
    }

    const order = await loadPurchase();

    if (!accepted) {
        const result = await api(
            `/api/purchasing/orders/${currentPurchaseId}/inspection`,
            {
                method: 'POST',
                body: JSON.stringify({ accepted: false })
            }
        );

        renderPurchase(result);
        await loadPurchases();

        toast('Поставка отклонена и возвращена.');
        return;
    }

    if (!order.deliveryLines?.length) {
        throw new Error('В поставке нет строк для проверки.');
    }

    openInspectionForm(order.deliveryLines);
}

// ---------------------------------------------------------------------------
// Приёмка поставки: индивидуальный срок годности для каждой строки.
// По каждой строке бэкенд создаёт отдельную складскую партию, поэтому
// сроки можно задавать разные — расход затем выполняется по FEFO.
// ---------------------------------------------------------------------------

function inspectionTodayIso() {
    const now = new Date();
    return now.getFullYear() + '-' +
        String(now.getMonth() + 1).padStart(2, '0') + '-' +
        String(now.getDate()).padStart(2, '0');
}

function ensureInspectionStyles() {
    if (document.getElementById('inspection-form-styles')) return;

    const style = document.createElement('style');
    style.id = 'inspection-form-styles';
    style.textContent = `
        .inspection-overlay{position:fixed;inset:0;background:rgba(15,23,42,.55);display:flex;align-items:center;justify-content:center;padding:16px;z-index:1000}
        .inspection-panel{background:#fff;color:#0f172a;border-radius:14px;max-width:560px;width:100%;max-height:90vh;overflow-y:auto;padding:24px;box-shadow:0 20px 60px rgba(0,0,0,.3)}
        .inspection-panel h3{margin:0 0 6px;font-size:18px}
        .inspection-hint{margin:0 0 16px;font-size:13px;color:#475569}
        .inspection-lines{display:flex;flex-direction:column;gap:12px;margin-bottom:16px}
        .inspection-line{border:1px solid #e2e8f0;border-radius:10px;padding:12px}
        .inspection-line.has-error{border-color:#dc2626}
        .inspection-line-info{display:flex;justify-content:space-between;gap:12px;margin-bottom:8px;font-size:14px}
        .inspection-line-info strong{font-weight:600}
        .inspection-line-info span{color:#64748b;white-space:nowrap}
        .inspection-line label{display:block;font-size:12px;color:#475569;margin-bottom:4px}
        .inspection-line input[type=date]{width:100%;padding:8px 10px;border:1px solid #cbd5e1;border-radius:8px;font:inherit;font-size:14px;box-sizing:border-box}
        .inspection-error{margin-top:6px;font-size:12px;color:#dc2626}
        .inspection-general-error{margin-bottom:12px;font-size:13px;color:#dc2626;font-weight:500}
        .inspection-general-error:empty{display:none}
        .inspection-actions{display:flex;justify-content:flex-end;gap:10px}
        .inspection-actions button{padding:9px 18px;border-radius:9px;border:1px solid #cbd5e1;background:transparent;color:#0f172a;font:inherit;font-size:14px;cursor:pointer}
        .inspection-actions button.primary{background:#16a34a;border-color:#16a34a;color:#fff;font-weight:600}
        .inspection-actions button.primary:disabled{opacity:.6;cursor:default}
        .inspection-actions button.secondary:hover{background:#f1f5f9}
    `;
    document.head.appendChild(style);
}

function closeInspectionForm() {
    const existing = document.querySelector('.inspection-overlay');
    if (!existing) return;

    document.removeEventListener('keydown', existing._onKeyDown);
    existing.remove();
}

function inspectionPrefillDate(value) {
    const date = String(value || '').slice(0, 10);
    return date && date >= inspectionTodayIso() ? date : '';
}

function openInspectionForm(deliveryLines) {
    closeInspectionForm();
    ensureInspectionStyles();

    const rowsHtml = deliveryLines.map(line => `
        <div class="inspection-line" data-line-id="${escapeHtml(line.id)}" data-product="${escapeHtml(line.productName)}">
            <div class="inspection-line-info">
                <strong>${escapeHtml(line.productName)}</strong>
                <span>${escapeHtml(line.deliveredQuantity)} ${escapeHtml(line.unit)}</span>
            </div>
            <label>Годен до</label>
            <input type="date" min="${inspectionTodayIso()}"
                   value="${escapeHtml(inspectionPrefillDate(line.expirationDate))}">
            <div class="inspection-error"></div>
        </div>
    `).join('');

    const overlay = document.createElement('div');
    overlay.className = 'inspection-overlay';
    overlay.innerHTML = `
        <div class="inspection-panel">
            <h3>Приёмка поставки</h3>
            <p class="inspection-hint">
                Укажите срок годности для каждой позиции. По каждой строке будет создана
                отдельная складская партия; при разных датах расход идёт по FEFO.
            </p>
            <div class="inspection-lines">${rowsHtml}</div>
            <div class="inspection-general-error"></div>
            <div class="inspection-actions">
                <button type="button" class="secondary" data-inspection-cancel>Отмена</button>
                <button type="button" class="primary" data-inspection-accept>Принять поставку</button>
            </div>
        </div>
    `;

    document.body.appendChild(overlay);

    overlay.querySelector('[data-inspection-cancel]').addEventListener('click', closeInspectionForm);

    overlay._onKeyDown = (event) => {
        if (event.key === 'Escape') closeInspectionForm();
    };
    document.addEventListener('keydown', overlay._onKeyDown);

    const acceptButton = overlay.querySelector('[data-inspection-accept]');
    acceptButton.addEventListener('click', () => submitInspectionForm(overlay, acceptButton));

    const firstEmpty = [...overlay.querySelectorAll('.inspection-line input')].find(input => !input.value);
    if (firstEmpty) firstEmpty.focus();
}

function applyInspectionError(message, rows, generalError) {
    let matched = false;

    rows.forEach(row => {
        const product = row.dataset.product;
        if (product && message.includes(product)) {
            row.querySelector('.inspection-error').textContent = message;
            row.classList.add('has-error');
            matched = true;
        }
    });

    if (!matched) generalError.textContent = message;
}

async function submitInspectionForm(overlay, acceptButton) {
    const generalError = overlay.querySelector('.inspection-general-error');
    generalError.textContent = '';

    const rows = [...overlay.querySelectorAll('.inspection-line')];
    const lines = [];
    let valid = true;

    rows.forEach(row => {
        const input = row.querySelector('input');
        const error = row.querySelector('.inspection-error');

        error.textContent = '';
        row.classList.remove('has-error');

        if (!input.value) {
            error.textContent = 'Укажите срок годности';
            row.classList.add('has-error');
            valid = false;
        } else if (input.value < inspectionTodayIso()) {
            error.textContent = 'Дата не может быть в прошлом';
            row.classList.add('has-error');
            valid = false;
        } else {
            lines.push({
                deliveryLineId: row.dataset.lineId,
                expirationDate: input.value
            });
        }
    });

    if (!valid) {
        generalError.textContent = 'Заполните срок годности для всех позиций.';
        return;
    }

    acceptButton.disabled = true;
    acceptButton.textContent = 'Отправка…';

    try {
        const result = await api(
            `/api/purchasing/orders/${currentPurchaseId}/inspection`,
            {
                method: 'POST',
                body: JSON.stringify({
                    accepted: true,
                    lines
                })
            }
        );

        closeInspectionForm();

        renderPurchase(result);

        await loadPurchases();
        await loadStock();
        await loadMovements();

        toast('Поставка принята, продукты оприходованы на склад.');
    } catch (e) {
        applyInspectionError(String(e.message || e), rows, generalError);
    } finally {
        acceptButton.disabled = false;
        acceptButton.textContent = 'Принять поставку';
    }
}

async function loadPurchases(page = 0) {
    currentPurchasePage = page;
    const result = await api(`/api/purchasing/orders?page=${page}&size=20`);
    const orders = pagedContent(result);
    const meta = pagedMeta(result, orders.length);

    $('purchase-history').innerHTML = orders.length
        ? orders.map(order => `
            <tr>
                <td>${escapeHtml(order.supplierName)}</td>
                <td>${new Date(order.createdAt).toLocaleDateString('ru-RU')}</td>
                <td>
                    <span class="status-pill ${statusClass(order.status)}">
                        ${statusLabel(order.status)}
                    </span>
                </td>
                <td>
                    <button class="button button-light button-small"
                        data-open-purchase="${order.id}">Открыть</button>
                </td>
            </tr>
        `).join('')
        : '<tr><td colspan="4" class="empty">Закупок пока нет</td></tr>';

    document.querySelectorAll('[data-open-purchase]').forEach(button => {
        button.addEventListener('click', () => {
            loadPurchase(button.dataset.openPurchase)
                .catch(e => toast(e.message, true));
        });
    });

    $('summary-purchases').textContent = meta.totalElements;

    renderPagination(
        'purchases-pagination',
        meta.page,
        meta.totalPages,
        nextPage => loadPurchases(nextPage)
            .catch(e => toast(e.message, true))
    );
}

/* =========================
   Склад
   ========================= */

async function loadStock() {
    const rows = await api('/api/inventory/stock');

    $('stock-table').innerHTML = rows.length
        ? rows.map(item => `
            <tr>
                <td>${escapeHtml(item.productName)}</td>
                <td>${item.totalQuantity} ${escapeHtml(item.unit)}</td>
                <td>${item.usableQuantity} ${escapeHtml(item.unit)}</td>
                <td>${item.criticalStockLevel} ${escapeHtml(item.unit)}</td>
                <td>
                    <span class="status-pill ${item.critical ? 'danger' : 'active'}">
                        ${item.critical ? 'Критический' : 'Норма'}
                    </span>
                </td>
                <td>
                    <button class="button button-light button-small"
                        data-product-batches="${item.productId}">Партии</button>
                </td>
            </tr>
        `).join('')
        : '<tr><td colspan="6" class="empty">Нет продуктов</td></tr>';

    document.querySelectorAll('[data-product-batches]').forEach(button => {
        button.addEventListener('click', () => {
            loadBatches(button.dataset.productBatches)
                .catch(e => toast(e.message, true));
        });
    });

    $('summary-stock').textContent = rows.length;
}

async function loadBatches(productId, page = 0) {
    currentBatchProductId = productId;
    currentBatchPage = page;
    const result = await api(
        `/api/inventory/products/${productId}/batches?page=${page}&size=20`
    );
    const rows = result.content;

    $('batches-panel').hidden = false;

    $('batches-title').textContent = rows.length
        ? `Партии: ${rows[0].productName}`
        : 'Складские партии';

    $('batches-meta').textContent = `Количество партий: ${result.totalElements}`;

    $('batches-table').innerHTML = rows.length
        ? rows.map(batch => `
            <tr>
                <td>${escapeHtml(batch.id.slice(0, 8))}</td>
                <td>${batch.receivedQuantity}</td>
                <td>${batch.remainingQuantity}</td>
                <td>${batch.expirationDate}</td>
                <td>${new Date(batch.receivedAt).toLocaleString('ru-RU')}</td>
            </tr>
        `).join('')
        : '<tr><td colspan="5" class="empty">Для этого продукта партий пока нет.</td></tr>';

    renderPagination(
        'batches-pagination',
        result.page,
        result.totalPages,
        nextPage => loadBatches(currentBatchProductId, nextPage)
            .catch(e => toast(e.message, true))
    );

    $('batches-panel').scrollIntoView({
        behavior: 'smooth',
        block: 'nearest'
    });
}

async function loadCritical() {
    const rows = await api('/api/inventory/critical-stock');

    $('critical-list').innerHTML = rows.length
        ? rows.map(item => `
            <div class="critical-item">
                <span>${escapeHtml(item.productName)}</span>
                <strong>
                    ${item.usableQuantity} / ${item.criticalStockLevel} ${escapeHtml(item.unit)}
                </strong>
                <button class="button button-light button-small"
                    data-restock-product="${item.productId}"
                    data-restock-quantity="${Math.max(1, Number(item.criticalStockLevel) - Number(item.usableQuantity))}">
                    Создать закупку
                </button>
            </div>
        `).join('')
        : '<span class="muted">Критических остатков нет.</span>';

    document.querySelectorAll('[data-restock-product]').forEach(button => {
        button.addEventListener('click', () => {
            createRestockDraft(
                button.dataset.restockProduct,
                button.dataset.restockQuantity
            ).catch(e => toast(e.message, true));
        });
    });

    $('summary-critical').textContent = rows.length;
}

async function createRestockDraft(productId, suggestedQuantity) {
    const quantityText = prompt(
        'Количество для заказа поставщику:',
        String(suggestedQuantity)
    );

    if (quantityText === null) return;

    const quantity = Number(quantityText);

    if (!Number.isFinite(quantity) || quantity <= 0) {
        toast('Количество должно быть положительным числом. Пример: 2.5', true);
        return;
    }

    const order = await api('/api/purchasing/orders', {
        method: 'POST',
        body: JSON.stringify({
            supplierId: $('purchase-supplier').value
        })
    });

    currentPurchaseId = order.id;
    $('purchase-id').value = order.id;

    const updated = await api(`/api/purchasing/orders/${order.id}/lines`, {
        method: 'POST',
        body: JSON.stringify({
            productId,
            quantity
        })
    });

    renderPurchase(updated);
    await loadPurchases();

    document.getElementById('purchasing').scrollIntoView({
        behavior: 'smooth'
    });

    toast('Черновик закупки по критическому остатку создан.');
}

async function loadMovements(page = 0) {
    currentMovementPage = page;
    const result = await api(`/api/inventory/movements?page=${page}&size=20`);
    const rows = pagedContent(result);
    const meta = pagedMeta(result, rows.length);

    $('movement-table').innerHTML = rows.length
        ? rows.map(row => `
            <tr>
                <td>${new Date(row.occurredAt).toLocaleString('ru-RU')}</td>
                <td>${escapeHtml(row.productName)}</td>
                <td>${escapeHtml(row.movementType)}</td>
                <td>${row.quantity}</td>
                <td>${escapeHtml(row.note || '')}</td>
            </tr>
        `).join('')
        : '<tr><td colspan="5" class="empty">Операций пока нет</td></tr>';

    renderPagination(
        'movements-pagination',
        meta.page,
        meta.totalPages,
        nextPage => loadMovements(nextPage)
            .catch(e => toast(e.message, true))
    );
}

async function loadOutboxStatus() {
    const result = await api('/api/analytics/outbox-status');

    $('outbox-stats').innerHTML = `
        <div class="report-stat">
            <span>Ожидают отправки</span>
            <strong>${result.pending}</strong>
            <small>${result.retrying} с повторными попытками</small>
        </div>
        <div class="report-stat">
            <span>Обработано</span>
            <strong>${result.processed}</strong>
        </div>
    `;
}

async function consumeStock() {
    const result = await api('/api/inventory/consumptions', {
        method: 'POST',
        body: JSON.stringify({
            productId: $('consume-product').value,
            quantity: Number($('consume-quantity').value),
            note: $('consume-note').value
        })
    });

    await loadStock();
    await loadCritical();

    toast(`Расход зарегистрирован по ${result.length} партиям.`);
}

async function writeOffExpired() {
    const result = await api('/api/inventory/write-offs/expired', {
        method: 'POST',
        body: JSON.stringify({})
    });

    await loadStock();
    await loadCritical();
    await loadMovements();

    toast(`Списано просроченных партий: ${result.writtenOffBatches}.`);
}

/* =========================
   Инвентаризация
   ========================= */

async function createCount() {
    const count = await api('/api/inventory/counts', {
        method: 'POST'
    });

    currentCountId = count.id;
    $('count-id').value = count.id;

    renderCount(count);
    toast('Инвентаризация создана.');
}

async function loadCount(id = $('count-id').value.trim()) {
    if (!id) {
        throw new Error('Укажите ID инвентаризации.');
    }

    const count = await api(`/api/inventory/counts/${id}`);

    currentCountId = count.id;
    $('count-id').value = count.id;

    renderCount(count);

    return count;
}

function renderCount(count) {
    $('count-panel').hidden = false;

    $('count-meta').textContent =
        `${count.id} · ${statusLabel(count.status)}`;

    $('complete-count').disabled = count.status !== 'IN_PROGRESS';

    $('count-lines').innerHTML = count.lines.length
        ? count.lines.map(line => `
            <div class="count-line">
                <span>
                    <strong>${escapeHtml(line.productName)}</strong>
                    <br>
                    <small>
                        Партия до ${line.expirationDate}
                        · ожидалось ${line.expectedQuantity} ${escapeHtml(line.unit)}
                    </small>
                </span>
                <input
                    type="number"
                    min="0"
                    step="0.001"
                    data-count-line="${line.id}"
                    value="${line.countedQuantity ?? ''}"
                    placeholder="Факт"
                    ${count.status !== 'IN_PROGRESS' ? 'disabled' : ''}>
                <button
                    class="button button-light button-small"
                    data-save-count="${line.id}"
                    ${count.status !== 'IN_PROGRESS' ? 'disabled' : ''}>
                    Сохранить
                </button>
            </div>
        `).join('')
        : '<span class="muted">На складе нет партий для подсчёта.</span>';

    document.querySelectorAll('[data-count-line]').forEach(input => {
        input.addEventListener('input', () => clearLocalFieldError(input));
    });

    document.querySelectorAll('[data-save-count]').forEach(button => {
        button.addEventListener('click', async () => {
            try {
                const input = document.querySelector(
                    `[data-count-line="${button.dataset.saveCount}"]`
                );
                clearLocalFieldError(input);

                const updated = await api(
                    `/api/inventory/counts/${currentCountId}/lines/${button.dataset.saveCount}`,
                    {
                        method: 'PUT',
                        body: JSON.stringify({
                            countedQuantity: Number(input.value)
                        })
                    }
                );

                renderCount(updated);
                toast('Фактический остаток сохранён.');
            } catch (e) {
                setLocalFieldError(
                    document.querySelector(`[data-count-line="${button.dataset.saveCount}"]`),
                    String(e.message || e)
                );
                toast(e.message, true);
            }
        });
    });
}

async function completeCount() {
    const result = await api(
        `/api/inventory/counts/${currentCountId}/complete`,
        { method: 'POST' }
    );

    renderCount(result);

    await loadStock();
    await loadCritical();
    await loadMovements();

    toast('Инвентаризация завершена, остатки скорректированы.');
}

/* =========================
   Заказы
   ========================= */

async function createOrder() {
    const order = await api('/api/orders', {
        method: 'POST'
    });

    currentOrderId = order.id;
    $('order-id').value = order.id;

    renderOrder(order);

    await loadKitchen();
    await loadOrdersHistory();

    toast('Черновик заказа создан.');
}

async function loadOrder(id = $('order-id').value.trim()) {
    if (!id) {
        throw new Error('Укажите ID заказа.');
    }

    const order = await api(`/api/orders/${id}`);

    currentOrderId = order.id;
    $('order-id').value = order.id;

    renderOrder(order);
    await loadOrderHistory();

    return order;
}

function renderOrder(order) {
    $('order-status').textContent = statusLabel(order.status);
    $('order-status').className = `status-pill ${statusClass(order.status)}`;

    $('order-meta').textContent =
        `${order.id} · Создан ${new Date(order.createdAt).toLocaleString('ru-RU')}`;

    $('order-lines').innerHTML = order.lines.length
        ? order.lines.map(line => {
            let actions = '';

            if (order.status === 'DRAFT') {
                actions = `
                    <button class="button button-light button-small"
                        data-edit-line="${line.id}">Изменить</button>
                    <button class="button button-danger button-small"
                        data-remove-line="${line.id}">Удалить</button>
                `;
            } else if (order.status === 'PREPARING' && !line.ready) {
                actions = `
                    <button class="button button-light button-small"
                        data-ready-line="${line.id}">Готово</button>
                `;
            }

            return `
                <tr>
                    <td>${escapeHtml(line.menuItemName)}</td>
                    <td>${line.quantity}</td>
                    <td>${money(line.unitPrice)}</td>
                    <td>${money(line.lineTotal)}</td>
                    <td>
                        <span class="status-pill ${line.ready ? 'active' : ''}">
                            ${line.ready ? 'Готово' : 'Ожидает готовности'}
                        </span>
                    </td>
                    <td>${actions}</td>
                </tr>
            `;
        }).join('')
        : '<tr><td colspan="6" class="empty">В заказе пока нет позиций</td></tr>';

    $('order-total').textContent = money(order.totalAmount);

    document.querySelectorAll('[data-ready-line]').forEach(button => {
        button.addEventListener('click', async () => {
            try {
                const updated = await api(
                    `/api/orders/${currentOrderId}/lines/${button.dataset.readyLine}/ready`,
                    { method: 'POST' }
                );

                renderOrder(updated);
                await loadOrderHistory();
                await loadKitchen();
            } catch (e) {
                toast(e.message, true);
            }
        });
    });

    document.querySelectorAll('[data-edit-line]').forEach(button => {
        button.addEventListener('click', async () => {
            const line = order.lines.find(
                item => item.id === button.dataset.editLine
            );

            const value = prompt(
                `Новое количество для «${line.menuItemName}»:`,
                String(line.quantity)
            );

            if (value === null) return;

            const quantity = Number(value);

            if (!Number.isInteger(quantity) || quantity <= 0) {
                toast('Количество должно быть положительным целым числом. Пример: 2', true);
                return;
            }

            try {
                const updated = await api(
                    `/api/orders/${currentOrderId}/lines/${line.id}`,
                    {
                        method: 'PUT',
                        body: JSON.stringify({ quantity })
                    }
                );

                renderOrder(updated);
                await loadOrdersHistory();

                toast('Количество позиции изменено.');
            } catch (e) {
                toast(e.message, true);
            }
        });
    });

    document.querySelectorAll('[data-remove-line]').forEach(button => {
        button.addEventListener('click', async () => {
            if (!confirm('Удалить эту позицию из черновика заказа?')) return;

            try {
                const updated = await api(
                    `/api/orders/${currentOrderId}/lines/${button.dataset.removeLine}`,
                    { method: 'DELETE' }
                );

                renderOrder(updated);
                await loadOrdersHistory();

                toast('Позиция удалена.');
            } catch (e) {
                toast(e.message, true);
            }
        });
    });
}

async function addOrderLine() {
    if (!currentOrderId) {
        throw new Error('Сначала создайте или откройте заказ.');
    }

    const order = await api(`/api/orders/${currentOrderId}/lines`, {
        method: 'POST',
        body: JSON.stringify({
            menuItemId: $('order-product').value,
            quantity: Number($('order-quantity').value)
        })
    });

    renderOrder(order);
    await loadOrdersHistory();

    toast('Позиция добавлена в заказ.');
}

async function orderAction(action) {
    if (!currentOrderId) {
        throw new Error('Сначала создайте или откройте заказ.');
    }

    const order = await api(`/api/orders/${currentOrderId}/${action}`, {
        method: 'POST'
    });

    renderOrder(order);

    await loadOrderHistory();
    await loadKitchen();
    await loadOrdersHistory();

    toast(`Статус заказа: ${statusLabel(order.status)}.`);
}

async function loadOrderHistory() {
    if (!currentOrderId) return;

    const rows = await api(`/api/orders/${currentOrderId}/history`);

    $('order-history').innerHTML = rows.map(row => `
        <div class="history-entry">
            ${new Date(row.changedAt).toLocaleString('ru-RU')}
            · ${statusLabel(row.oldStatus)}
            → <strong>${statusLabel(row.newStatus)}</strong>
            · ${escapeHtml(row.note || '')}
        </div>
    `).join('');
}

async function loadKitchen() {
    const rows = await api('/api/orders/kitchen-board');

    $('kitchen-board').innerHTML = rows.length
        ? rows.map(order => `
            <div class="kitchen-card">
                <h4>Заказ ${escapeHtml(order.id.slice(0, 8))}</h4>
                <span class="status-pill ${statusClass(order.status)}">
                    ${statusLabel(order.status)}
                </span>
                <p>${order.lines.length} позиций · ${money(order.totalAmount)}</p>
                <p>${order.lines.filter(x => x.ready).length} из ${order.lines.length} готовы</p>
                <button class="button button-light button-small"
                    data-kitchen-open="${order.id}">Открыть заказ</button>
            </div>
        `).join('')
        : '<span class="muted">Заказов на кухне пока нет.</span>';

    document.querySelectorAll('[data-kitchen-open]').forEach(button => {
        button.addEventListener('click', () => {
            loadOrder(button.dataset.kitchenOpen)
                .catch(e => toast(e.message, true));
        });
    });

    $('summary-orders').textContent = rows.length;
}

async function loadOrdersHistory(page = 0) {
    currentOrdersPage = page;
    const result = await api(`/api/orders?page=${page}&size=20`);
    const rows = pagedContent(result);
    const meta = pagedMeta(result, rows.length);

    $('orders-history-table').innerHTML = rows.length
        ? rows.map(order => `
            <tr>
                <td>${escapeHtml(order.id.slice(0, 8))}</td>
                <td>${new Date(order.createdAt).toLocaleString('ru-RU')}</td>
                <td>${money(order.totalAmount)}</td>
                <td>
                    <span class="status-pill ${statusClass(order.status)}">
                        ${statusLabel(order.status)}
                    </span>
                </td>
                <td>
                    <button class="button button-light button-small"
                        data-open-order="${order.id}">Открыть</button>
                </td>
            </tr>
        `).join('')
        : '<tr><td colspan="5" class="empty">Заказов пока нет</td></tr>';

    document.querySelectorAll('[data-open-order]').forEach(button => {
        button.addEventListener('click', () => {
            loadOrder(button.dataset.openOrder)
                .catch(e => toast(e.message, true));
        });
    });

    renderPagination(
        'orders-pagination',
        meta.page,
        meta.totalPages,
        nextPage => loadOrdersHistory(nextPage)
            .catch(e => toast(e.message, true))
    );
}

/* =========================
   Аналитика
   ========================= */

async function loadReport() {
    const from = $('report-from').value;
    const to = $('report-to').value;

    if (!from || !to) {
        throw new Error('Выберите начало и конец периода.');
    }

    const report = await api(
        `/api/analytics/completed-orders?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`
    );

    $('report-result').innerHTML = `
        <div class="report-stats">
            <div class="report-stat">
                <span>Количество выданных заказов</span>
                <strong>${report.orderCount}</strong>
            </div>
            <div class="report-stat">
                <span>Общая сумма заказов</span>
                <strong>${money(report.totalAmount)}</strong>
            </div>
        </div>
        <p class="helper">
            Период: ${report.from} — ${report.to}.
            Источник данных: ClickHouse.
        </p>
    `;
}

/* =========================
   Обработчики кнопок
   ========================= */

function showErrors() {
    document.querySelectorAll('[data-purchase-action]').forEach(button => {
        button.addEventListener('click', () => {
            purchaseAction(button.dataset.purchaseAction)
                .catch(e => toast(e.message, true));
        });
    });

    document.querySelectorAll('[data-order-action]').forEach(button => {
        button.addEventListener('click', () => {
            orderAction(button.dataset.orderAction)
                .catch(e => toast(e.message, true));
        });
    });
}

function bindEvents() {
    $('create-purchase').addEventListener('click', () => {
        createPurchase().catch(e => toast(e.message, true));
    });

    $('load-purchase').addEventListener('click', () => {
        loadPurchase().catch(e => toast(e.message, true));
    });

    $('add-purchase-line').addEventListener('click', () => {
        addPurchaseLine().catch(e => toast(e.message, true));
    });

    $('accept-delivery').addEventListener('click', () => {
        inspectPurchase(true).catch(e => toast(e.message, true));
    });

    $('reject-delivery').addEventListener('click', () => {
        inspectPurchase(false).catch(e => toast(e.message, true));
    });

    $('refresh-purchases').addEventListener('click', () => {
        loadPurchases().catch(e => toast(e.message, true));
    });

    $('refresh-stock').addEventListener('click', () => {
        loadStock().catch(e => toast(e.message, true));
    });

    $('refresh-critical').addEventListener('click', () => {
        loadCritical().catch(e => toast(e.message, true));
    });

    $('refresh-movements').addEventListener('click', () => {
        loadMovements().catch(e => toast(e.message, true));
    });

    $('refresh-outbox').addEventListener('click', () => {
        loadOutboxStatus().catch(e => toast(e.message, true));
    });

    $('consume-stock').addEventListener('click', () => {
        consumeStock().catch(e => {
            setLocalFieldError($('consume-quantity'), String(e.message || e));
            toast(e.message, true);
        });
    });
    $('consume-quantity').addEventListener('input', () => {
        clearLocalFieldError($('consume-quantity'));
    });

    $('write-off-expired').addEventListener('click', () => {
        writeOffExpired().catch(e => toast(e.message, true));
    });

    $('create-count').addEventListener('click', () => {
        createCount().catch(e => toast(e.message, true));
    });

    $('load-count').addEventListener('click', () => {
        loadCount().catch(e => toast(e.message, true));
    });

    $('complete-count').addEventListener('click', () => {
        const missing = [...document.querySelectorAll('[data-count-line]')]
            .filter(input => input.value.trim() === '');

        if (missing.length > 0) {
            missing.forEach(input => setLocalFieldError(
                input,
                'Укажите фактическое количество для этой партии.'
            ));
            return;
        }

        completeCount().catch(e => {
            toast(e.message, true);
        });
    });

    $('create-order').addEventListener('click', () => {
        createOrder().catch(e => toast(e.message, true));
    });

    $('load-order').addEventListener('click', () => {
        loadOrder().catch(e => toast(e.message, true));
    });

    $('add-order-line').addEventListener('click', () => {
        addOrderLine().catch(e => toast(e.message, true));
    });

    $('refresh-kitchen').addEventListener('click', () => {
        loadKitchen().catch(e => toast(e.message, true));
    });

    $('refresh-kitchen-2').addEventListener('click', () => {
        loadKitchen().catch(e => toast(e.message, true));
    });

    $('refresh-orders').addEventListener('click', () => {
        loadOrdersHistory().catch(e => toast(e.message, true));
    });

    $('load-report').addEventListener('click', () => {
        loadReport().catch(e => toast(e.message, true));
    });

    $('refresh-all').addEventListener('click', () => {
        Promise.all([
            loadSummary(),
            loadPurchases(),
            loadStock(),
            loadCritical(),
            loadMovements(),
            loadKitchen(),
            loadOrdersHistory(),
            loadOutboxStatus()
        ]).catch(e => toast(e.message, true));
    });
}

/* =========================
   Запуск приложения
   ========================= */

async function init() {
    $('today-label').textContent = new Date().toLocaleDateString('ru-RU', {
        weekday: 'short',
        day: 'numeric',
        month: 'long',
        year: 'numeric'
    });

    const today = new Date(
        Date.now() - new Date().getTimezoneOffset() * 60000
    ).toISOString().slice(0, 10);

    $('report-from').value = today;
    $('report-to').value = today;

    bindEvents();
    showErrors();

    try {
        await loadCatalogs();

        await Promise.all([
            loadHealth(),
            loadSummary(),
            loadPurchases(),
            loadStock(),
            loadCritical(),
            loadMovements(),
            loadKitchen(),
            loadOrdersHistory(),
            loadOutboxStatus()
        ]);
    } catch (e) {
        toast(e.message, true);
    }
}

document.addEventListener('DOMContentLoaded', init);


/* ==================================================
   Проверка введённых данных и понятные сообщения
   ================================================== */

(() => {
    'use strict';

    const UUID_PATTERN =
        /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

    const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

    const UUID_EXAMPLE = '550e8400-e29b-41d4-a716-446655440000';

    function get(id) {
        return document.getElementById(id);
    }

    function ensureErrorPanel() {
        let panel = get('validation-message');

        if (panel) return panel;

        panel = document.createElement('section');
        panel.id = 'validation-message';
        panel.setAttribute('role', 'alert');
        panel.hidden = true;

        panel.innerHTML = `
            <strong>Не удалось выполнить операцию</strong>
            <p class="error-text"></p>
            <p class="error-example"></p>
        `;

        const main = document.querySelector('main.content');

        if (main) {
            main.insertBefore(panel, main.firstChild);
        } else {
            document.body.insertBefore(panel, document.body.firstChild);
        }

        return panel;
    }

    function showError(message, example) {
        const panel = ensureErrorPanel();
        panel.hidden = true;
    }

    function clearError() {
        const panel = get('validation-message');

        if (panel) {
            panel.hidden = true;
        }
    }

    function addHint(id, text) {
        const input = get(id);

        if (!input || input.dataset.uxHintAdded) return;

        input.dataset.uxHintAdded = 'true';

        const hint = document.createElement('small');
        hint.className = 'ux-help';
        hint.textContent = text;

        const target = input.closest('.inline-field') || input;

        target.insertAdjacentElement('afterend', hint);
    }

    function errorHolder(input) {
        return input.closest('.field')
            || input.closest('.count-line')
            || input.closest('.inline-field')
            || input.parentElement;
    }

    function markInvalid(input, message, example) {
        if (!input) return;
        setLocalFieldError(input, message);
    }

    function clearInvalid(input) {
        if (!input) return;

        input.removeAttribute('aria-invalid');

        const holder = errorHolder(input);
        const error = holder.querySelector('.ux-field-error');

        if (error) {
            error.remove();
        }
    }

    function isValidDate(value) {
        if (!DATE_PATTERN.test(value)) return false;

        const [year, month, day] = value.split('-').map(Number);

        const date = new Date(Date.UTC(year, month - 1, day));

        return date.getUTCFullYear() === year
            && date.getUTCMonth() === month - 1
            && date.getUTCDate() === day;
    }

    function validateUuid(id, label) {
        const input = get(id);
        const value = input?.value.trim() || '';

        if (!input) return true;

        if (!UUID_PATTERN.test(value)) {
            markInvalid(
                input,
                `${label}: укажите корректный UUID.`,
                UUID_EXAMPLE
            );

            return false;
        }

        clearInvalid(input);
        return true;
    }

    function validatePositiveNumber(id, label, integerOnly = false) {
        const input = get(id);

        if (!input) return true;

        const value = input.value.trim();
        const number = Number(value);

        const valid = value !== ''
            && Number.isFinite(number)
            && number > 0
            && (!integerOnly || Number.isInteger(number));

        if (!valid) {
            markInvalid(
                input,
                integerOnly
                    ? `${label}: введите целое число больше нуля.`
                    : `${label}: введите число больше нуля.`,
                integerOnly ? '2' : '2.5'
            );

            return false;
        }

        clearInvalid(input);
        return true;
    }

    function validateReportPeriod() {
        const from = get('report-from');
        const to = get('report-to');

        if (!from?.value || !isValidDate(from.value)) {
            markInvalid(
                from,
                'Укажите дату начала в формате ГГГГ-ММ-ДД.',
                '2026-12-01'
            );

            return false;
        }

        clearInvalid(from);

        if (!to?.value || !isValidDate(to.value)) {
            markInvalid(
                to,
                'Укажите дату окончания в формате ГГГГ-ММ-ДД.',
                '2026-12-20'
            );

            return false;
        }

        clearInvalid(to);

        if (from.value > to.value) {
            markInvalid(
                to,
                'Дата окончания не может быть раньше даты начала.',
                'с 2026-12-01 по 2026-12-20'
            );

            return false;
        }

        return true;
    }

    function validateCountLine(button) {
        const lineId = button.dataset.saveCount;

        const input = document.querySelector(
            `[data-count-line="${CSS.escape(lineId)}"]`
        );

        if (!input) return true;

        const value = input.value.trim();
        const number = Number(value);

        if (
            value === ''
            || !Number.isFinite(number)
            || number < 0
        ) {
            markInvalid(
                input,
                'Фактическое количество должно быть числом не меньше нуля.',
                '0 или 2.5'
            );

            return false;
        }

        clearInvalid(input);
        return true;
    }

    function validateBeforeAction(button) {
        switch (button.id) {
            case 'load-purchase':
                return validateUuid('purchase-id', 'ID закупки');

            case 'load-order':
                return validateUuid('order-id', 'ID заказа');

            case 'load-count':
                return validateUuid('count-id', 'ID инвентаризации');

            case 'add-purchase-line':
                return validatePositiveNumber(
                    'purchase-quantity',
                    'Количество продукта'
                );

            case 'consume-stock':
                return validatePositiveNumber(
                    'consume-quantity',
                    'Количество расхода'
                );

            case 'add-order-line':
                return validatePositiveNumber(
                    'order-quantity',
                    'Количество блюд',
                    true
                );

            case 'load-report':
                return validateReportPeriod();

            default:
                if (button.matches('[data-save-count]')) {
                    return validateCountLine(button);
                }

                return true;
        }
    }

    function explainApiError(message, url, status) {
        const value = String(message || '').trim();
        const lower = value.toLowerCase();
        const path = String(url || '').toLowerCase();

        if (
            path.includes('/inspection')
            || lower.includes('expiration')
            || lower.includes('годност')
            || lower.includes('localdate')
        ) {
            return {
                message: value || 'Не удалось сохранить дату срока годности.',
                example: 'дата в формате ГГГГ-ММ-ДД, например 2027-01-15'
            };
        }

        if (
            lower.includes('uuid')
            || lower.includes('failed to convert')
            || lower.includes('invalid uuid')
            || status === 404
        ) {
            return {
                message: value || 'Запись не найдена. Проверьте идентификатор.',
                example: UUID_EXAMPLE
            };
        }

        if (
            lower.includes('quantity')
            || lower.includes('количеств')
            || lower.includes('decimalmin')
            || lower.includes('positive')
            || lower.includes('greater than')
            || lower.includes('must be greater')
        ) {
            if (
                lower.includes('stock')
                || lower.includes('остат')
                || lower.includes('достат')
            ) {
                return {
                    message: value,
                    example: 'укажите количество не больше пригодного остатка на складе'
                };
            }

            return {
                message: value,
                example: path.includes('/api/orders')
                    ? 'целое число от 1, например 2'
                    : 'число больше 0, например 2.5'
            };
        }

        if (
            lower.includes('period')
            || lower.includes('период')
            || lower.includes('from')
            || lower.includes('дата начала')
        ) {
            return {
                message: value,
                example: 'начало не позже окончания, например с 2026-12-01 по 2026-12-20'
            };
        }

        if (
            lower.includes('empty')
            || lower.includes('пуст')
            || lower.includes('позици')
        ) {
            return {
                message: value,
                example: 'сначала добавьте хотя бы одну позицию, например бургер в количестве 1'
            };
        }

        if (
            lower.includes('status')
            || lower.includes('state')
            || lower.includes('состояни')
            || lower.includes('статус')
            || lower.includes('нельзя')
        ) {
            return {
                message: value,
                example: 'проверьте текущий статус. Для заказа: черновик → передать на кухню → начать приготовление → отметить все позиции готовыми → выдать'
            };
        }

        return {
            message: value || `Запрос завершился ошибкой (HTTP ${status}).`,
            example: `UUID: ${UUID_EXAMPLE}; количество: 2.5; дата: 2027-01-15`
        };
    }

    function installFetchErrorMessages() {
        const originalFetch = window.fetch.bind(window);

        window.fetch = async (input, init = {}) => {
            const response = await originalFetch(input, init);

            if (response.ok) {
                return response;
            }

            const url = typeof input === 'string'
                ? input
                : input?.url || '';

            const responseText = await response.clone().text();

            let payload = null;

            try {
                payload = responseText ? JSON.parse(responseText) : null;
            } catch {
                payload = responseText;
            }

            const rawMessage = typeof payload === 'string'
                ? payload
                : payload?.error || payload?.message || '';

            const result = explainApiError(
                rawMessage,
                url,
                response.status
            );

            const readable =
                `${result.message}${result.example ? ` Пример: ${result.example}.` : ''}`;

            return new Response(
                JSON.stringify({ error: readable }),
                {
                    status: response.status,
                    statusText: response.statusText,
                    headers: {
                        'Content-Type': 'application/json; charset=utf-8'
                    }
                }
            );
        };
    }

    function installHints() {
        addHint(
            'purchase-id',
            `Формат UUID. Пример: ${UUID_EXAMPLE}`
        );

        addHint(
            'order-id',
            `Формат UUID. Пример: ${UUID_EXAMPLE}`
        );

        addHint(
            'count-id',
            `Формат UUID. Пример: ${UUID_EXAMPLE}`
        );

        addHint(
            'purchase-quantity',
            'Число больше нуля. Пример: 15 или 2.5.'
        );

        addHint(
            'consume-quantity',
            'Число больше нуля и не больше пригодного остатка. Пример: 2.5.'
        );

        addHint(
            'order-quantity',
            'Целое число от 1. Пример: 2.'
        );

        addHint(
            'report-from',
            'Формат даты: ГГГГ-ММ-ДД. Пример: 2026-12-01.'
        );

        addHint(
            'report-to',
            'Дата окончания не раньше даты начала. Пример: 2026-12-20.'
        );
    }

    function installInputCleanup() {
        document.addEventListener('input', event => {
            if (
                event.target instanceof HTMLInputElement
                && event.target.hasAttribute('aria-invalid')
            ) {
                clearInvalid(event.target);
                clearError();
            }
        });

        document.addEventListener('change', event => {
            if (
                event.target instanceof HTMLSelectElement
                || event.target instanceof HTMLInputElement
            ) {
                clearError();
            }
        });
    }

    function installActionValidation() {
        document.addEventListener('click', event => {
            const button = event.target.closest('button');

            if (!button) return;

            if (!validateBeforeAction(button)) {
                event.preventDefault();
                event.stopImmediatePropagation();
            } else {
                clearError();
            }
        }, true);
    }

    function installErrorToastBridge() {
        window.showValidationError = () => {};
    }

    function installValidationStyles() {
        const style = document.createElement('style');

        style.textContent = `
            #validation-message {
                margin: 0 0 24px;
                padding: 16px 18px;
                border: 1px solid #222;
                border-radius: 8px;
                background: #fff;
                color: #111;
            }

            #validation-message strong {
                display: block;
                margin-bottom: 8px;
                font-size: 15px;
            }

            #validation-message .error-text {
                margin: 0 0 6px;
                font-size: 14px;
                line-height: 1.5;
            }

            #validation-message .error-example {
                margin: 0;
                color: #555;
                font-size: 13px;
                line-height: 1.5;
            }

            .ux-help {
                display: block;
                margin-top: 6px;
                color: #666;
                font-size: 12px;
                line-height: 1.4;
            }

            .ux-field-error {
                display: block;
                margin-top: 6px;
                color: #8f3535;
                font-size: 12px;
            }

            [aria-invalid="true"] {
                border-color: #8f3535 !important;
                outline: 1px solid #8f3535;
            }
        `;

        document.head.appendChild(style);
    }

    installFetchErrorMessages();
    installErrorToastBridge();
    installValidationStyles();

    document.addEventListener('DOMContentLoaded', () => {
        installHints();
        installInputCleanup();
        installActionValidation();
    });
})();
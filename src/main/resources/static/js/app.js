const $ = (id) => document.getElementById(id);
let currentPurchaseId = null;
let currentOrderId = null;
let currentCountId = null;

async function api(url, options = {}) {
    const response = await fetch(url, {
        ...options,
        headers: { ...(options.body ? { 'Content-Type': 'application/json' } : {}), ...(options.headers || {}) }
    });
    const text = await response.text();
    let body = null;
    try { body = text ? JSON.parse(text) : null; } catch { body = text; }
    if (!response.ok) throw new Error(body?.error || body?.message || `Ошибка HTTP ${response.status}`);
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

function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, ch => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[ch]));
}

function money(value) {
    return new Intl.NumberFormat('ru-RU', { style: 'currency', currency: 'RUB' }).format(Number(value || 0));
}

function statusClass(status) {
    if (['ACCEPTED','COMPLETED','READY'].includes(status)) return 'active';
    if (['SUBMITTED','CONFIRMED','SHIPPED','ARRIVED','PREPARING','IN_PROGRESS'].includes(status)) return 'warning';
    if (['REJECTED','RETURNED','CANCELLED'].includes(status)) return 'danger';
    return '';
}

function statusLabel(status) {
    const labels = {
        DRAFT:'Черновик', SUBMITTED:'Отправлен', CONFIRMED:'Подтверждён', REJECTED:'Отклонён',
        SHIPPED:'Отгружен', ARRIVED:'Прибыл', ACCEPTED:'Принят', RETURNED:'Возвращён',
        PREPARING:'Готовится', READY:'Готов', COMPLETED:'Выдан', CANCELLED:'Отменён',
        IN_PROGRESS:'В процессе'
    };
    return labels[status] || status || '—';
}

async function loadCatalogs() {
    const [suppliers, products, menu] = await Promise.all([
        api('/api/purchasing/suppliers'), api('/api/purchasing/products'), api('/api/orders/menu')
    ]);
    $('purchase-supplier').innerHTML = suppliers.map(x => `<option value="${x.id}">${escapeHtml(x.name)}</option>`).join('');
    const productOptions = products.map(x => `<option value="${x.id}">${escapeHtml(x.name)} (${escapeHtml(x.unit)})</option>`).join('');
    ['purchase-product','consume-product'].forEach(id => $(id).innerHTML = productOptions);
    $('order-product').innerHTML = menu.map(item => `<option value="${item.id}">${escapeHtml(item.name)} — ${money(item.price)}</option>`).join('');
}

async function loadHealth() {
    try {
        await api('/api/health');
        $('server-state').textContent = 'Доступен';
    } catch { $('server-state').textContent = 'Недоступен'; }
}

async function loadSummary() {
    try {
        const [purchases, stock, kitchen, critical] = await Promise.all([
            api('/api/purchasing/orders'), api('/api/inventory/stock'), api('/api/orders/kitchen-board'), api('/api/inventory/critical-stock')
        ]);
        $('summary-purchases').textContent = purchases.length;
        $('summary-stock').textContent = stock.length;
        $('summary-orders').textContent = kitchen.length;
        $('summary-critical').textContent = critical.length;
    } catch (e) { toast(e.message, true); }
}

async function createPurchase() {
    const order = await api('/api/purchasing/orders', { method:'POST', body:JSON.stringify({ supplierId:$('purchase-supplier').value }) });
    currentPurchaseId = order.id;
    $('purchase-id').value = order.id;
    renderPurchase(order);
    await loadPurchases();
    toast('Черновик закупки создан.');
}

async function loadPurchase(id = $('purchase-id').value.trim()) {
    if (!id) throw new Error('Укажите ID закупки.');
    const order = await api(`/api/purchasing/orders/${id}`);
    currentPurchaseId = order.id;
    $('purchase-id').value = order.id;
    renderPurchase(order);
    return order;
}

function renderPurchase(order) {
    $('purchase-status').textContent = statusLabel(order.status);
    $('purchase-status').className = `status-pill ${statusClass(order.status)}`;
    $('purchase-meta').textContent = `Заказ ${order.id} · ${order.supplierName} · ${new Date(order.createdAt).toLocaleString('ru-RU')}`;
    $('purchase-lines').innerHTML = order.lines.length ? order.lines.map(line => `<tr><td>${escapeHtml(line.productName)}</td><td>${line.quantity}</td><td>${escapeHtml(line.unit)}</td><td>${order.status === 'DRAFT' ? `<button class="button button-danger button-small" data-remove-purchase-line="${line.productId}">Удалить</button>` : ''}</td></tr>`).join('') : '<tr><td colspan="4" class="empty">В закупке пока нет позиций</td></tr>';
    $('purchase-delivery-lines').innerHTML = (order.deliveryLines || []).map(line => `<div class="delivery-item">${escapeHtml(line.productName)} · ${line.deliveredQuantity} ${escapeHtml(line.unit)} · проверка: ${escapeHtml(line.inspectionResult)} · годен до: ${escapeHtml(line.expirationDate || 'не указан')}</div>`).join('');
    document.querySelectorAll('[data-remove-purchase-line]').forEach(button => button.addEventListener('click', async () => {
        if (!confirm('Удалить продукт из черновика закупки?')) return;
        try {
            const updated = await api(`/api/purchasing/orders/${currentPurchaseId}/lines/${button.dataset.removePurchaseLine}`, { method: 'DELETE' });
            renderPurchase(updated); toast('Позиция удалена из закупки.');
        } catch (e) { toast(e.message, true); }
    }));
}

async function addPurchaseLine() {
    if (!currentPurchaseId) throw new Error('Сначала создайте или откройте закупку.');
    const order = await api(`/api/purchasing/orders/${currentPurchaseId}/lines`, { method:'POST', body:JSON.stringify({ productId:$('purchase-product').value, quantity:Number($('purchase-quantity').value) }) });
    renderPurchase(order); toast('Позиция добавлена в закупку.');
}

async function purchaseAction(action) {
    if (!currentPurchaseId) throw new Error('Сначала создайте или откройте закупку.');
    const order = await api(`/api/purchasing/orders/${currentPurchaseId}/${action}`, { method:'POST' });
    renderPurchase(order); await loadPurchases(); toast(`Статус закупки: ${statusLabel(order.status)}.`);
}

async function inspectPurchase(accepted) {
    if (!currentPurchaseId) throw new Error('Сначала откройте закупку.');
    const order = await loadPurchase();
    if (!accepted) {
        const result = await api(`/api/purchasing/orders/${currentPurchaseId}/inspection`, {method:'POST', body:JSON.stringify({accepted:false})});
        renderPurchase(result); await loadPurchases(); toast('Поставка отклонена и возвращена.'); return;
    }
    if (!order.deliveryLines?.length) throw new Error('В поставке нет строк для проверки.');
    const date = prompt('Введите срок годности для всех позиций в формате ГГГГ-ММ-ДД:', '2027-01-15');
    if (!date) return;
    const lines = order.deliveryLines.map(line => ({deliveryLineId:line.id, expirationDate:date}));
    const result = await api(`/api/purchasing/orders/${currentPurchaseId}/inspection`, {method:'POST', body:JSON.stringify({accepted:true, lines})});
    renderPurchase(result); await loadPurchases(); await loadStock(); await loadMovements(); toast('Поставка принята, продукты оприходованы на склад.');
}

async function loadPurchases() {
    const orders = await api('/api/purchasing/orders');
    $('purchase-history').innerHTML = orders.length ? orders.map(order => `<tr><td>${escapeHtml(order.supplierName)}</td><td>${new Date(order.createdAt).toLocaleDateString('ru-RU')}</td><td><span class="status-pill ${statusClass(order.status)}">${statusLabel(order.status)}</span></td><td><button class="button button-light button-small" data-open-purchase="${order.id}">Открыть</button></td></tr>`).join('') : '<tr><td colspan="4" class="empty">Закупок пока нет</td></tr>';
    document.querySelectorAll('[data-open-purchase]').forEach(button => button.addEventListener('click', () => loadPurchase(button.dataset.openPurchase).catch(e => toast(e.message,true))));
    $('summary-purchases').textContent = orders.length;
}

async function loadStock() {
    const rows = await api('/api/inventory/stock');
    $('stock-table').innerHTML = rows.length ? rows.map(item => `<tr><td>${escapeHtml(item.productName)}</td><td>${item.totalQuantity} ${escapeHtml(item.unit)}</td><td>${item.usableQuantity} ${escapeHtml(item.unit)}</td><td>${item.criticalStockLevel} ${escapeHtml(item.unit)}</td><td><span class="status-pill ${item.critical?'danger':'active'}">${item.critical?'Критический':'Норма'}</span></td><td><button class="button button-light button-small" data-product-batches="${item.productId}">Партии</button></td></tr>`).join('') : '<tr><td colspan="6" class="empty">Нет продуктов</td></tr>';
    document.querySelectorAll('[data-product-batches]').forEach(button => button.addEventListener('click', () => {
        loadBatches(button.dataset.productBatches).catch(e => toast(e.message, true));
    }));
    $('summary-stock').textContent = rows.length;
}


async function loadBatches(productId) {
    const rows = await api(`/api/inventory/products/${productId}/batches`);
    $('batches-panel').hidden = false;
    $('batches-title').textContent = rows.length ? `Партии: ${rows[0].productName}` : 'Складские партии';
    $('batches-meta').textContent = `Количество партий: ${rows.length}`;
    $('batches-table').innerHTML = rows.length ? rows.map(batch => `<tr><td>${escapeHtml(batch.id.slice(0, 8))}</td><td>${batch.receivedQuantity}</td><td>${batch.remainingQuantity}</td><td>${batch.expirationDate}</td><td>${new Date(batch.receivedAt).toLocaleString('ru-RU')}</td></tr>`).join('') : '<tr><td colspan="5" class="empty">Для этого продукта партий пока нет.</td></tr>' ;
    $('batches-panel').scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}

async function loadCritical() {
    const rows = await api('/api/inventory/critical-stock');
    $('critical-list').innerHTML = rows.length ? rows.map(item => `<div class="critical-item"><span>${escapeHtml(item.productName)}</span><strong>${item.usableQuantity} / ${item.criticalStockLevel} ${escapeHtml(item.unit)}</strong><button class="button button-light button-small" data-restock-product="${item.productId}" data-restock-quantity="${Math.max(1, Number(item.criticalStockLevel) - Number(item.usableQuantity))}">Создать закупку</button></div>`).join('') : '<span class="muted">Критических остатков нет.</span>';
    document.querySelectorAll('[data-restock-product]').forEach(button => button.addEventListener('click', () => {
        createRestockDraft(button.dataset.restockProduct, button.dataset.restockQuantity).catch(e => toast(e.message, true));
    }));
    $('summary-critical').textContent = rows.length;
}

async function createRestockDraft(productId, suggestedQuantity) {
    const quantityText = prompt('Количество для заказа поставщику:', String(suggestedQuantity));
    if (quantityText === null) return;
    const quantity = Number(quantityText);
    if (!Number.isFinite(quantity) || quantity <= 0) { toast('Количество должно быть положительным числом.', true); return; }
    const order = await api('/api/purchasing/orders', { method: 'POST', body: JSON.stringify({ supplierId: $('purchase-supplier').value }) });
    currentPurchaseId = order.id;
    $('purchase-id').value = order.id;
    const updated = await api(`/api/purchasing/orders/${order.id}/lines`, { method: 'POST', body: JSON.stringify({ productId, quantity }) });
    renderPurchase(updated);
    await loadPurchases();
    document.getElementById('purchasing').scrollIntoView({ behavior: 'smooth' });
    toast('Черновик закупки по критическому остатку создан.');
}

async function loadMovements() {
    const rows = await api('/api/inventory/movements');
    $('movement-table').innerHTML = rows.length ? rows.map(row => `<tr><td>${new Date(row.occurredAt).toLocaleString('ru-RU')}</td><td>${escapeHtml(row.productName)}</td><td>${escapeHtml(row.movementType)}</td><td>${row.quantity}</td><td>${escapeHtml(row.note || '')}</td></tr>`).join('') : '<tr><td colspan="5" class="empty">Операций пока нет</td></tr>';
}

async function loadOutboxStatus() {
    const result = await api('/api/analytics/outbox-status');
    $('outbox-stats').innerHTML = `<div class="report-stat"><span>Ожидают отправки</span><strong>${result.pending}</strong><small>${result.retrying} с повторными попытками</small></div><div class="report-stat"><span>Обработано</span><strong>${result.processed}</strong></div>`;
}

async function consumeStock() {
    const result = await api('/api/inventory/consumptions', {method:'POST', body:JSON.stringify({productId:$('consume-product').value, quantity:Number($('consume-quantity').value), note:$('consume-note').value})});
    await loadStock(); await loadCritical();
    toast(`Расход зарегистрирован по ${result.length} партиям.`);
}

async function writeOffExpired() {
    const result = await api('/api/inventory/write-offs/expired', {method:'POST', body:JSON.stringify({})});
    await loadStock(); await loadCritical(); await loadMovements();
    toast(`Списано просроченных партий: ${result.writtenOffBatches}.`);
}

async function createCount() {
    const count = await api('/api/inventory/counts', {method:'POST'});
    currentCountId = count.id; $('count-id').value = count.id; renderCount(count); toast('Инвентаризация создана.');
}

async function loadCount(id = $('count-id').value.trim()) {
    if (!id) throw new Error('Укажите ID инвентаризации.');
    const count = await api(`/api/inventory/counts/${id}`);
    currentCountId = count.id; $('count-id').value = count.id; renderCount(count); return count;
}

function renderCount(count) {
    $('count-panel').hidden = false;
    $('count-meta').textContent = `${count.id} · ${statusLabel(count.status)}`;
    $('complete-count').disabled = count.status !== 'IN_PROGRESS';
    $('count-lines').innerHTML = count.lines.length ? count.lines.map(line => `<div class="count-line"><span><strong>${escapeHtml(line.productName)}</strong><br><small>Партия до ${line.expirationDate} · ожидалось ${line.expectedQuantity} ${escapeHtml(line.unit)}</small></span><input type="number" min="0" step="0.001" data-count-line="${line.id}" value="${line.countedQuantity ?? ''}" placeholder="Факт" ${count.status!=='IN_PROGRESS'?'disabled':''}><button class="button button-light button-small" data-save-count="${line.id}" ${count.status!=='IN_PROGRESS'?'disabled':''}>Сохранить</button></div>`).join('') : '<span class="muted">На складе нет партий для подсчёта.</span>';
    document.querySelectorAll('[data-save-count]').forEach(button => button.addEventListener('click', async () => {
        try { const input = document.querySelector(`[data-count-line="${button.dataset.saveCount}"]`); const updated = await api(`/api/inventory/counts/${currentCountId}/lines/${button.dataset.saveCount}`, {method:'PUT',body:JSON.stringify({countedQuantity:Number(input.value)})}); renderCount(updated); toast('Фактический остаток сохранён.'); }
        catch(e) { toast(e.message,true); }
    }));
}

async function completeCount() {
    const result = await api(`/api/inventory/counts/${currentCountId}/complete`, {method:'POST'});
    renderCount(result); await loadStock(); await loadCritical(); await loadMovements(); toast('Инвентаризация завершена, остатки скорректированы.');
}

async function createOrder() {
    const order = await api('/api/orders', {method:'POST'});
    currentOrderId = order.id; $('order-id').value = order.id; renderOrder(order); await loadKitchen(); await loadOrdersHistory(); toast('Черновик заказа создан.');
}

async function loadOrder(id = $('order-id').value.trim()) {
    if (!id) throw new Error('Укажите ID заказа.');
    const order = await api(`/api/orders/${id}`); currentOrderId = order.id; $('order-id').value = order.id; renderOrder(order); await loadOrderHistory(); return order;
}

function renderOrder(order) {
    $('order-status').textContent = statusLabel(order.status);
    $('order-status').className = `status-pill ${statusClass(order.status)}`;
    $('order-meta').textContent = `${order.id} · Создан ${new Date(order.createdAt).toLocaleString('ru-RU')}`;
    $('order-lines').innerHTML = order.lines.length ? order.lines.map(line => {
        let actions = '';
        if (order.status === 'DRAFT') {
            actions = `<button class="button button-light button-small" data-edit-line="${line.id}">Изменить</button> <button class="button button-danger button-small" data-remove-line="${line.id}">Удалить</button>`;
        } else if (order.status === 'PREPARING' && !line.ready) {
            actions = `<button class="button button-light button-small" data-ready-line="${line.id}">Готово</button>`;
        }
        return `<tr><td>${escapeHtml(line.menuItemName)}</td><td>${line.quantity}</td><td>${money(line.unitPrice)}</td><td>${money(line.lineTotal)}</td><td><span class="status-pill ${line.ready?'active':''}">${line.ready?'Готово':'Ожидает готовности'}</span></td><td>${actions}</td></tr>`;
    }).join('') : '<tr><td colspan="6" class="empty">В заказе пока нет позиций</td></tr>';
    $('order-total').textContent = money(order.totalAmount);

    document.querySelectorAll('[data-ready-line]').forEach(button => button.addEventListener('click', async () => {
        try {
            const updated = await api(`/api/orders/${currentOrderId}/lines/${button.dataset.readyLine}/ready`, { method: 'POST' });
            renderOrder(updated); await loadOrderHistory(); await loadKitchen();
        } catch (e) { toast(e.message, true); }
    }));
    document.querySelectorAll('[data-edit-line]').forEach(button => button.addEventListener('click', async () => {
        const line = order.lines.find(item => item.id === button.dataset.editLine);
        const value = prompt(`Новое количество для «${line.menuItemName}»:`, String(line.quantity));
        if (value === null) return;
        const quantity = Number(value);
        if (!Number.isInteger(quantity) || quantity <= 0) { toast('Количество должно быть положительным целым числом.', true); return; }
        try {
            const updated = await api(`/api/orders/${currentOrderId}/lines/${line.id}`, { method: 'PUT', body: JSON.stringify({ quantity }) });
            renderOrder(updated); await loadOrdersHistory(); toast('Количество позиции изменено.');
        } catch (e) { toast(e.message, true); }
    }));
    document.querySelectorAll('[data-remove-line]').forEach(button => button.addEventListener('click', async () => {
        if (!confirm('Удалить эту позицию из черновика заказа?')) return;
        try {
            const updated = await api(`/api/orders/${currentOrderId}/lines/${button.dataset.removeLine}`, { method: 'DELETE' });
            renderOrder(updated); await loadOrdersHistory(); toast('Позиция удалена.');
        } catch (e) { toast(e.message, true); }
    }));
}

async function addOrderLine() {
    if (!currentOrderId) throw new Error('Сначала создайте или откройте заказ.');
    const order = await api(`/api/orders/${currentOrderId}/lines`,{method:'POST',body:JSON.stringify({menuItemId:$('order-product').value,quantity:Number($('order-quantity').value)})});
    renderOrder(order); await loadOrdersHistory(); toast('Позиция добавлена в заказ.');
}

async function orderAction(action) {
    if (!currentOrderId) throw new Error('Сначала создайте или откройте заказ.');
    const order = await api(`/api/orders/${currentOrderId}/${action}`,{method:'POST'});
    renderOrder(order); await loadOrderHistory(); await loadKitchen(); await loadOrdersHistory(); toast(`Статус заказа: ${statusLabel(order.status)}.`);
}

async function loadOrderHistory() {
    if (!currentOrderId) return;
    const rows = await api(`/api/orders/${currentOrderId}/history`);
    $('order-history').innerHTML = rows.map(row => `<div class="history-entry">${new Date(row.changedAt).toLocaleString('ru-RU')} · ${statusLabel(row.oldStatus)} → <strong>${statusLabel(row.newStatus)}</strong> · ${escapeHtml(row.note || '')}</div>`).join('');
}

async function loadKitchen() {
    const rows = await api('/api/orders/kitchen-board');
    $('kitchen-board').innerHTML = rows.length ? rows.map(order => `<div class="kitchen-card"><h4>Заказ ${escapeHtml(order.id.slice(0,8))}</h4><span class="status-pill ${statusClass(order.status)}">${statusLabel(order.status)}</span><p>${order.lines.length} позиций · ${money(order.totalAmount)}</p><p>${order.lines.filter(x=>x.ready).length} из ${order.lines.length} готовы</p><button class="button button-light button-small" data-kitchen-open="${order.id}">Открыть заказ</button></div>`).join('') : '<span class="muted">Заказов на кухне пока нет.</span>';
    document.querySelectorAll('[data-kitchen-open]').forEach(button => button.addEventListener('click', () => loadOrder(button.dataset.kitchenOpen).catch(e=>toast(e.message,true))));
    $('summary-orders').textContent = rows.length;
}

async function loadOrdersHistory() {
    const rows = await api('/api/orders');
    $('orders-history-table').innerHTML = rows.length ? rows.map(order => `<tr><td>${escapeHtml(order.id.slice(0, 8))}</td><td>${new Date(order.createdAt).toLocaleString('ru-RU')}</td><td>${money(order.totalAmount)}</td><td><span class="status-pill ${statusClass(order.status)}">${statusLabel(order.status)}</span></td><td><button class="button button-light button-small" data-open-order="${order.id}">Открыть</button></td></tr>`).join('') : '<tr><td colspan="5" class="empty">Заказов пока нет</td></tr>' ;
    document.querySelectorAll('[data-open-order]').forEach(button => button.addEventListener('click', () => loadOrder(button.dataset.openOrder).catch(e => toast(e.message, true))));
}

async function loadReport() {
    const from = $('report-from').value, to = $('report-to').value;
    if (!from || !to) throw new Error('Выберите начало и конец периода.');
    const report = await api(`/api/analytics/completed-orders?from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`);
    $('report-result').innerHTML = `<div class="report-stats"><div class="report-stat"><span>Количество выданных заказов</span><strong>${report.orderCount}</strong></div><div class="report-stat"><span>Общая сумма заказов</span><strong>${money(report.totalAmount)}</strong></div></div><p class="helper">Период: ${report.from} — ${report.to}. Источник данных: ClickHouse.</p>`;
}

function showErrors() {
    document.querySelectorAll('[data-purchase-action]').forEach(button => button.addEventListener('click', () => purchaseAction(button.dataset.purchaseAction).catch(e=>toast(e.message,true))));
    document.querySelectorAll('[data-order-action]').forEach(button => button.addEventListener('click', () => orderAction(button.dataset.orderAction).catch(e=>toast(e.message,true))));
}

function bindEvents() {
    $('create-purchase').addEventListener('click',()=>createPurchase().catch(e=>toast(e.message,true)));
    $('load-purchase').addEventListener('click',()=>loadPurchase().catch(e=>toast(e.message,true)));
    $('add-purchase-line').addEventListener('click',()=>addPurchaseLine().catch(e=>toast(e.message,true)));
    $('accept-delivery').addEventListener('click',()=>inspectPurchase(true).catch(e=>toast(e.message,true)));
    $('reject-delivery').addEventListener('click',()=>inspectPurchase(false).catch(e=>toast(e.message,true)));
    $('refresh-purchases').addEventListener('click',()=>loadPurchases().catch(e=>toast(e.message,true)));
    $('refresh-stock').addEventListener('click',()=>loadStock().catch(e=>toast(e.message,true)));
    $('refresh-critical').addEventListener('click',()=>loadCritical().catch(e=>toast(e.message,true)));
    $('refresh-movements').addEventListener('click',()=>loadMovements().catch(e=>toast(e.message,true)));
    $('refresh-outbox').addEventListener('click',()=>loadOutboxStatus().catch(e=>toast(e.message,true)));
    $('consume-stock').addEventListener('click',()=>consumeStock().catch(e=>toast(e.message,true)));
    $('write-off-expired').addEventListener('click',()=>writeOffExpired().catch(e=>toast(e.message,true)));
    $('create-count').addEventListener('click',()=>createCount().catch(e=>toast(e.message,true)));
    $('load-count').addEventListener('click',()=>loadCount().catch(e=>toast(e.message,true)));
    $('complete-count').addEventListener('click',()=>completeCount().catch(e=>toast(e.message,true)));
    $('create-order').addEventListener('click',()=>createOrder().catch(e=>toast(e.message,true)));
    $('load-order').addEventListener('click',()=>loadOrder().catch(e=>toast(e.message,true)));
    $('add-order-line').addEventListener('click',()=>addOrderLine().catch(e=>toast(e.message,true)));
    $('refresh-kitchen').addEventListener('click',()=>loadKitchen().catch(e=>toast(e.message,true)));
    $('refresh-kitchen-2').addEventListener('click',()=>loadKitchen().catch(e=>toast(e.message,true)));
    $('refresh-orders').addEventListener('click',()=>loadOrdersHistory().catch(e=>toast(e.message,true)));
    $('load-report').addEventListener('click',()=>loadReport().catch(e=>toast(e.message,true)));
    $('refresh-all').addEventListener('click',()=>Promise.all([loadSummary(),loadPurchases(),loadStock(),loadCritical(),loadMovements(),loadKitchen(),loadOrdersHistory(),loadOutboxStatus()]));
}

async function init() {
    $('today-label').textContent = new Date().toLocaleDateString('ru-RU',{weekday:'short',day:'numeric',month:'long',year:'numeric'});
    const today = new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0,10);
    $('report-from').value = today; $('report-to').value = today;
    bindEvents(); showErrors();
    try { await loadCatalogs(); await Promise.all([loadHealth(),loadSummary(),loadPurchases(),loadStock(),loadCritical(),loadMovements(),loadKitchen(),loadOrdersHistory(),loadOutboxStatus()]); }
    catch(e) { toast(e.message,true); }
}

document.addEventListener('DOMContentLoaded', init);

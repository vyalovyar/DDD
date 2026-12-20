/* Lightweight client-side validation and readable API error examples.
 * This file is loaded after app.js and does not change backend endpoints. */
(() => {
    'use strict';

    const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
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
        panel.innerHTML = '<strong>Не удалось выполнить операцию</strong><p class="error-text"></p><p class="error-example"></p>';

        const main = document.querySelector('main.content');
        if (main) main.insertBefore(panel, main.firstChild);
        else document.body.insertBefore(panel, document.body.firstChild);
        return panel;
    }

    function showError(message, example) {
        const panel = ensureErrorPanel();
        panel.querySelector('.error-text').textContent = message;
        panel.querySelector('.error-example').textContent = example ? `Пример: ${example}` : '';
        panel.hidden = false;
        panel.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    }

    function clearError() {
        const panel = get('validation-message');
        if (panel) panel.hidden = true;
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
        return input.closest('.field') || input.closest('.count-line')
            || input.closest('.inline-field')?.parentElement || input.parentElement;
    }

    function markInvalid(input, message, example) {
        input.setAttribute('aria-invalid', 'true');
        const holder = errorHolder(input);
        let error = holder.querySelector('.ux-field-error');
        if (!error) {
            error = document.createElement('small');
            error.className = 'ux-field-error';
            holder.appendChild(error);
        }
        error.textContent = message;
        input.focus();
        showError(message, example || 'Исправьте значение в выделенном поле и повторите операцию.');
    }

    function clearInvalid(input) {
        input.removeAttribute('aria-invalid');
        const holder = errorHolder(input);
        const error = holder.querySelector('.ux-field-error');
        if (error) error.remove();
    }

    function isValidDate(value) {
        if (!DATE_PATTERN.test(value)) return false;
        const [year, month, day] = value.split('-').map(Number);
        const date = new Date(Date.UTC(year, month - 1, day));
        return date.getUTCFullYear() === year && date.getUTCMonth() === month - 1 && date.getUTCDate() === day;
    }

    function validateUuid(id, label) {
        const input = get(id);
        const value = input?.value.trim() || '';
        if (!input) return true;
        if (!UUID_PATTERN.test(value)) {
            markInvalid(input, `${label}: укажите корректный UUID.`, UUID_EXAMPLE);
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
        const valid = value !== '' && Number.isFinite(number) && number > 0 && (!integerOnly || Number.isInteger(number));
        if (!valid) {
            markInvalid(input, integerOnly
                ? `${label}: введите целое число больше нуля.`
                : `${label}: введите число больше нуля.`, integerOnly ? '2' : '2.5');
            return false;
        }
        clearInvalid(input);
        return true;
    }

    function validateReportPeriod() {
        const from = get('report-from');
        const to = get('report-to');
        if (!from?.value || !isValidDate(from.value)) {
            markInvalid(from, 'Укажите дату начала в формате ГГГГ-ММ-ДД.', '2026-12-01');
            return false;
        }
        clearInvalid(from);
        if (!to?.value || !isValidDate(to.value)) {
            markInvalid(to, 'Укажите дату окончания в формате ГГГГ-ММ-ДД.', '2026-12-20');
            return false;
        }
        clearInvalid(to);
        if (from.value > to.value) {
            markInvalid(to, 'Дата окончания не может быть раньше даты начала.', 'с 2026-12-01 по 2026-12-20');
            return false;
        }
        return true;
    }

    function validateCountLine(button) {
        const lineId = button.dataset.saveCount;
        const input = document.querySelector(`[data-count-line="${CSS.escape(lineId)}"]`);
        if (!input) return true;
        const value = input.value.trim();
        const number = Number(value);
        if (value === '' || !Number.isFinite(number) || number < 0) {
            markInvalid(input, 'Фактическое количество должно быть числом не меньше нуля.', '0 или 2.5');
            return false;
        }
        clearInvalid(input);
        return true;
    }

    function validateBeforeAction(button) {
        switch (button.id) {
            case 'load-purchase': return validateUuid('purchase-id', 'ID закупки');
            case 'load-order': return validateUuid('order-id', 'ID заказа');
            case 'load-count': return validateUuid('count-id', 'ID инвентаризации');
            case 'add-purchase-line': return validatePositiveNumber('purchase-quantity', 'Количество продукта');
            case 'consume-stock': return validatePositiveNumber('consume-quantity', 'Количество расхода');
            case 'add-order-line': return validatePositiveNumber('order-quantity', 'Количество блюд', true);
            case 'load-report': return validateReportPeriod();
            default:
                if (button.matches('[data-save-count]')) return validateCountLine(button);
                return true;
        }
    }

    function explainApiError(message, url, status) {
        const value = String(message || '').trim();
        const lower = value.toLowerCase();
        const path = String(url || '').toLowerCase();

        if (path.includes('/inspection') || lower.includes('expiration') || lower.includes('годност') || lower.includes('localdate')) {
            return {
                message: value || 'Не удалось сохранить дату срока годности.',
                example: 'дата в формате ГГГГ-ММ-ДД, например 2027-01-15'
            };
        }
        if (lower.includes('uuid') || lower.includes('failed to convert') || lower.includes('invalid uuid') || status === 404) {
            return {
                message: value || 'Запись не найдена. Проверьте идентификатор.',
                example: UUID_EXAMPLE
            };
        }
        if (lower.includes('quantity') || lower.includes('количеств') || lower.includes('decimalmin') || lower.includes('positive') || lower.includes('greater than') || lower.includes('must be greater')) {
            if (lower.includes('stock') || lower.includes('остат') || lower.includes('достат')) {
                return {
                    message: value,
                    example: 'укажите количество не больше пригодного остатка на складе'
                };
            }
            return {
                message: value,
                example: path.includes('/api/orders') ? 'целое число от 1, например 2' : 'число больше 0, например 2.5'
            };
        }
        if (lower.includes('period') || lower.includes('период') || lower.includes('from') || lower.includes('дата начала')) {
            return {
                message: value,
                example: 'начало не позже окончания, например с 2026-12-01 по 2026-12-20'
            };
        }
        if (lower.includes('empty') || lower.includes('пуст') || lower.includes('позици')) {
            return {
                message: value,
                example: 'сначала добавьте хотя бы одну позицию, например бургер в количестве 1'
            };
        }
        if (lower.includes('status') || lower.includes('state') || lower.includes('состояни') || lower.includes('статус') || lower.includes('нельзя')) {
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
            if (response.ok) return response;

            const url = typeof input === 'string' ? input : input?.url || '';
            const payload = await response.clone().json().catch(() => null);
            const rawMessage = payload?.error || payload?.message || '';
            const result = explainApiError(rawMessage, url, response.status);
            const readable = `${result.message}${result.example ? ` Пример: ${result.example}.` : ''}`;

            return new Response(JSON.stringify({ error: readable }), {
                status: response.status,
                statusText: response.statusText,
                headers: { 'Content-Type': 'application/json; charset=utf-8' }
            });
        };
    }

    function installHints() {
        addHint('purchase-id', `Формат UUID. Пример: ${UUID_EXAMPLE}`);
        addHint('order-id', `Формат UUID. Пример: ${UUID_EXAMPLE}`);
        addHint('count-id', `Формат UUID. Пример: ${UUID_EXAMPLE}`);
        addHint('purchase-quantity', 'Число больше нуля. Пример: 15 или 2.5.');
        addHint('consume-quantity', 'Число больше нуля и не больше пригодного остатка. Пример: 2.5.');
        addHint('order-quantity', 'Целое число от 1. Пример: 2.');
        addHint('report-from', 'Формат даты: ГГГГ-ММ-ДД. Пример: 2026-12-01.');
        addHint('report-to', 'Дата окончания не раньше даты начала. Пример: 2026-12-20.');
    }

    function installInputCleanup() {
        document.addEventListener('input', event => {
            if (event.target instanceof HTMLInputElement && event.target.hasAttribute('aria-invalid')) {
                clearInvalid(event.target);
            }
        });
        document.addEventListener('change', event => {
            if (event.target instanceof HTMLSelectElement || event.target instanceof HTMLInputElement) {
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

    function installFriendlyToast() {
        const originalToast = window.toast;
        if (typeof originalToast === 'function') {
            window.toast = function (message, isError = false) {
                originalToast(message, isError);
                if (isError) showError(String(message), '');
            };
        }
    }

    // app.js is loaded immediately before this file. Install wrappers now,
    // before app.js starts its initial API requests on DOMContentLoaded.
    installFetchErrorMessages();
    installFriendlyToast();

    document.addEventListener('DOMContentLoaded', () => {
        installHints();
        installInputCleanup();
        installActionValidation();
    });
})();

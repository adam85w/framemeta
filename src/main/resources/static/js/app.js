// FrameMeta - small progressive enhancements. Every page also works without JavaScript.
document.addEventListener('DOMContentLoaded', () => {
    initDropzones();
    initFilter();
    initFieldEditor();
    initConfirmations();
    initTagExamples();
});

/** Shows the chosen file name and highlights drop zones while a file is dragged over them. */
function initDropzones() {
    document.querySelectorAll('.dropzone').forEach(zone => {
        const input = zone.querySelector('input[type=file]');
        const output = zone.querySelector('.dropzone-file');
        const update = () => {
            const file = input.files && input.files[0];
            output.textContent = file ? `${file.name} (${(file.size / 1024 / 1024).toFixed(2)} MB)` : '';
            zone.classList.toggle('has-file', Boolean(file));
        };
        input.addEventListener('change', update);
        ['dragenter', 'dragover'].forEach(type => input.addEventListener(type, () => zone.classList.add('dragover')));
        ['dragleave', 'drop'].forEach(type => input.addEventListener(type, () => zone.classList.remove('dragover')));
        update();
    });
}

/** Filters metadata tables by tag name or value. */
function initFilter() {
    const input = document.querySelector('[data-filter]');
    if (!input) {
        return;
    }
    const counter = document.querySelector('[data-filter-count]');
    input.addEventListener('input', () => {
        const query = input.value.trim().toLowerCase();
        let visible = 0;
        document.querySelectorAll('[data-filter-group]').forEach(group => {
            let groupVisible = 0;
            group.querySelectorAll('tbody tr').forEach(row => {
                const match = !query || row.textContent.toLowerCase().includes(query);
                row.hidden = !match;
                if (match) {
                    groupVisible++;
                }
            });
            group.hidden = groupVisible === 0;
            visible += groupVisible;
        });
        if (counter) {
            counter.textContent = query ? `${visible} matching value(s)` : '';
        }
    });
}

/** Highlights changed and deleted rows in the EXIF editor and shows the number of pending changes. */
function initFieldEditor() {
    const form = document.querySelector('[data-field-editor]');
    if (!form) {
        return;
    }
    const button = form.querySelector('[data-save-button]');
    const label = button ? button.textContent : '';
    const refresh = () => {
        let changes = 0;
        form.querySelectorAll('tbody tr').forEach(row => {
            const value = row.querySelector('[data-original]');
            const remove = row.querySelector('input[type=checkbox]');
            const changed = value && value.value.trim() !== value.dataset.original.trim();
            const deleted = remove && remove.checked;
            row.classList.toggle('changed', Boolean(changed) && !deleted);
            row.classList.toggle('deleted', Boolean(deleted));
            if (changed || deleted) {
                changes++;
            }
        });
        if (button) {
            button.disabled = changes === 0;
            button.textContent = changes ? `${label} (${changes})` : label;
        }
    };
    form.addEventListener('input', refresh);
    form.addEventListener('change', refresh);
    refresh();
}

/** Asks for confirmation before destructive actions. */
function initConfirmations() {
    document.querySelectorAll('form[data-confirm]').forEach(form => {
        form.addEventListener('submit', event => {
            if (!window.confirm(form.dataset.confirm)) {
                event.preventDefault();
            }
        });
    });
}

/** Shows an example value for the tag selected in the "Add or replace a tag" form. */
function initTagExamples() {
    const select = document.querySelector('[data-tag-select]');
    const input = document.querySelector('[data-tag-value]');
    if (!select || !input) {
        return;
    }
    const update = () => {
        const option = select.selectedOptions[0];
        input.placeholder = option && option.dataset.example ? `e.g. ${option.dataset.example}` : '';
    };
    select.addEventListener('change', update);
    update();
}

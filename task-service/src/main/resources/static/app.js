const tasksUrl = '/api/tarefas';
let notificationsUrl;
const taskForm = document.querySelector('#task-form');
const taskList = document.querySelector('#task-list');
const notificationList = document.querySelector('#notification-list');
const errorMessage = document.querySelector('#error-message');
const taskIdInput = document.querySelector('#task-id');
const titleInput = document.querySelector('#title');
const descriptionInput = document.querySelector('#description');
const formHeading = document.querySelector('#form-heading');
const submitButton = document.querySelector('#submit-button');
const cancelEditButton = document.querySelector('#cancel-edit');
let tasks = [];

async function request(url, options = {}) {
    const response = await fetch(url, options);
    if (!response.ok) {
        const details = await response.text();
        throw new Error(details || `Erro HTTP ${response.status}`);
    }
    return response.status === 204 ? null : response.json();
}

function showError(message) {
    errorMessage.textContent = message;
    errorMessage.classList.remove('d-none');
}

function clearError() {
    errorMessage.textContent = '';
    errorMessage.classList.add('d-none');
}

function createTaskCard(task) {
    const card = document.createElement('article');
    card.className = 'card shadow-sm';

    const content = document.createElement('div');
    content.className = 'card-body';

    const title = document.createElement('h3');
    title.className = 'h6';
    title.textContent = task.title;

    const description = document.createElement('p');
    description.className = 'task-description text-secondary mb-3';
    description.textContent = task.description || 'Sem descrição';

    const status = document.createElement('span');
    status.className = `badge ${task.completed ? 'text-bg-success' : 'text-bg-secondary'}`;
    status.textContent = task.completed ? 'Concluída' : 'Pendente';

    const actions = document.createElement('div');
    actions.className = 'd-flex flex-wrap gap-2 mt-3';
    actions.append(
        createActionButton('Editar', 'outline-primary', 'edit', task.id),
        createActionButton('Excluir', 'outline-danger', 'delete', task.id)
    );
    if (!task.completed) {
        actions.append(createActionButton('Concluir', 'success', 'complete', task.id));
    }

    content.append(title, description, status, actions);
    card.append(content);
    return card;
}

function createActionButton(label, style, action, id) {
    const button = document.createElement('button');
    button.className = `btn btn-sm btn-${style}`;
    button.type = 'button';
    button.dataset.action = action;
    button.dataset.id = id;
    button.textContent = label;
    return button;
}

async function loadTasks() {
    tasks = await request(tasksUrl);
    taskList.replaceChildren();
    if (tasks.length === 0) {
        const empty = document.createElement('p');
        empty.className = 'text-secondary';
        empty.textContent = 'Nenhuma tarefa cadastrada.';
        taskList.append(empty);
        return;
    }
    tasks.forEach(task => taskList.append(createTaskCard(task)));
}

async function loadNotifications() {
    notificationList.replaceChildren();
    try {
        if (!notificationsUrl) {
            const config = await request('/api/config');
            notificationsUrl = config.notificationServiceUrl;
        }
        const notifications = await request(notificationsUrl);
        if (notifications.length === 0) {
            appendNotificationMessage('Nenhuma notificação recebida.');
            return;
        }
        notifications.forEach(notification => {
            const item = document.createElement('li');
            item.className = 'list-group-item px-0';
            item.textContent = `${notification.message} · ${new Date(notification.createdAt).toLocaleString('pt-BR')}`;
            notificationList.append(item);
        });
    } catch {
        appendNotificationMessage('Serviço de notificações indisponível.');
    }
}

function appendNotificationMessage(message) {
    const item = document.createElement('li');
    item.className = 'list-group-item px-0 text-secondary';
    item.textContent = message;
    notificationList.append(item);
}

function resetForm() {
    taskForm.reset();
    taskIdInput.value = '';
    formHeading.textContent = 'Nova tarefa';
    submitButton.textContent = 'Cadastrar tarefa';
    cancelEditButton.classList.add('d-none');
}

taskForm.addEventListener('submit', async event => {
    event.preventDefault();
    clearError();
    const id = taskIdInput.value;
    const method = id ? 'PUT' : 'POST';
    try {
        await request(id ? `${tasksUrl}/${id}` : tasksUrl, {
            method,
            headers: {'Content-Type': 'application/json'},
            body: JSON.stringify({title: titleInput.value, description: descriptionInput.value})
        });
        resetForm();
        await loadTasks();
        await loadNotifications();
    } catch (error) {
        showError(`Não foi possível salvar a tarefa: ${error.message}`);
    }
});

taskList.addEventListener('click', async event => {
    const button = event.target.closest('button[data-action]');
    if (!button) {
        return;
    }
    clearError();
    const {action, id} = button.dataset;
    if (action === 'edit') {
        const task = tasks.find(item => String(item.id) === id);
        taskIdInput.value = task.id;
        titleInput.value = task.title;
        descriptionInput.value = task.description || '';
        formHeading.textContent = 'Editar tarefa';
        submitButton.textContent = 'Salvar alterações';
        cancelEditButton.classList.remove('d-none');
        titleInput.focus();
        return;
    }

    const options = action === 'complete' ? {method: 'PATCH'} : {method: 'DELETE'};
    const url = action === 'complete' ? `${tasksUrl}/${id}/concluir` : `${tasksUrl}/${id}`;
    try {
        await request(url, options);
        await loadTasks();
        await loadNotifications();
    } catch (error) {
        showError(`Não foi possível atualizar a tarefa: ${error.message}`);
    }
});

cancelEditButton.addEventListener('click', resetForm);
document.querySelector('#refresh-notifications').addEventListener('click', loadNotifications);

Promise.all([loadTasks(), loadNotifications()]).catch(error => {
    showError(`Não foi possível carregar as tarefas: ${error.message}`);
});

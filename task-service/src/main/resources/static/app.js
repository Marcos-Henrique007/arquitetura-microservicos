const tasksUrl = '/api/tarefas';
let notificationsUrl;
const taskForm = document.querySelector('#task-form');
const taskList = document.querySelector('#task-list');
const notificationList = document.querySelector('#notification-list');
const refreshNotificationsButton = document.querySelector('#refresh-notifications');
const errorMessage = document.querySelector('#error-message');
const taskIdInput = document.querySelector('#task-id');
const titleInput = document.querySelector('#title');
const descriptionInput = document.querySelector('#description');
const formHeading = document.querySelector('#form-heading');
const submitButton = document.querySelector('#submit-button');
const cancelEditButton = document.querySelector('#cancel-edit');
let tasks = [];

class HttpRequestError extends Error {
    constructor(status) {
        super(`HTTP ${status}`);
        this.status = status;
    }
}

class NetworkRequestError extends Error {
    constructor(cause) {
        super('A requisição não recebeu uma resposta.');
        this.cause = cause;
    }
}

class InvalidResponseError extends Error {
    constructor(cause) {
        super('O servidor retornou uma resposta inválida.');
        this.cause = cause;
    }
}

async function request(url, options = {}) {
    let response;
    try {
        response = await fetch(url, options);
    } catch (error) {
        throw new NetworkRequestError(error);
    }
    if (!response.ok) {
        throw new HttpRequestError(response.status);
    }
    if (response.status === 204) {
        return null;
    }
    try {
        return await response.json();
    } catch (error) {
        throw new InvalidResponseError(error);
    }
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
    let requestStage = 'configuração';
    refreshNotificationsButton.disabled = true;
    refreshNotificationsButton.textContent = 'Carregando…';
    notificationList.replaceChildren();
    appendNotificationMessage('Carregando notificações…');
    try {
        if (!notificationsUrl) {
            const config = await request('/api/config');
            if (!config || typeof config.notificationServiceUrl !== 'string'
                    || config.notificationServiceUrl.trim() === '') {
                throw new InvalidResponseError(new Error('notificationServiceUrl ausente'));
            }
            notificationsUrl = config.notificationServiceUrl;
        }
        requestStage = 'serviço de notificações';
        const notifications = await request(notificationsUrl);
        if (!Array.isArray(notifications)) {
            throw new InvalidResponseError(new Error('A resposta não é uma lista'));
        }
        notificationList.replaceChildren();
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
    } catch (error) {
        console.error(`Falha ao carregar ${requestStage}.`, error);
        notificationList.replaceChildren();
        if (error instanceof HttpRequestError) {
            const service = requestStage === 'configuração' ? 'Task Service' : 'Notification Service';
            const availability = error.status >= 500 ? 'está indisponível' : 'recusou a requisição';
            appendNotificationMessage(
                `${service} ${availability} (HTTP ${error.status}). Use Atualizar para tentar novamente.`
            );
        } else if (error instanceof NetworkRequestError) {
            if (!navigator.onLine) {
                appendNotificationMessage(
                    'Sem conexão com a internet. Verifique a rede e use Atualizar para tentar novamente.'
                );
            } else if (requestStage === 'serviço de notificações') {
                appendNotificationMessage(
                    'Não foi possível conectar ao Notification Service. A conexão pode estar indisponível ' +
                    'ou o navegador pode ter bloqueado a chamada por CORS. Verifique TASK_SERVICE_ORIGIN ' +
                    'e o console do navegador; use Atualizar para tentar novamente.'
                );
            } else {
                appendNotificationMessage(
                    'Não foi possível obter a configuração do Task Service. Verifique a conexão e use ' +
                    'Atualizar para tentar novamente.'
                );
            }
        } else {
            appendNotificationMessage(
                'Não foi possível interpretar a resposta do serviço. Use Atualizar para tentar novamente.'
            );
        }
    } finally {
        refreshNotificationsButton.disabled = false;
        refreshNotificationsButton.textContent = 'Atualizar';
    }
}

function appendNotificationMessage(message) {
    const item = document.createElement('li');
    item.className = 'list-group-item px-0 text-secondary';
    item.setAttribute('role', 'status');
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
refreshNotificationsButton.addEventListener('click', loadNotifications);

Promise.all([loadTasks(), loadNotifications()]).catch(error => {
    showError(`Não foi possível carregar as tarefas: ${error.message}`);
});

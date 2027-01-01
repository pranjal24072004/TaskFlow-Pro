export const STATUSES = { TODO: 'To do', IN_PROGRESS: 'In progress', DONE: 'Done' };
export const PRIORITIES = { LOW: 'Low', MEDIUM: 'Medium', HIGH: 'High', URGENT: 'Urgent' };

// Call with tasks already scoped by the API. Views and downloads use the same result.
export function filterTasks(tasks, { query = '', status = 'ALL', priority = 'ALL' } = {}) {
  const search = query.trim().toLowerCase();
  return tasks.filter(task =>
    (status === 'ALL' || task.status === status) &&
    (priority === 'ALL' || (task.priority || 'MEDIUM') === priority) &&
    [task.title, task.description, task.ownerName].join(' ').toLowerCase().includes(search)
  );
}

function quote(value) {
  let text = String(value ?? '');
  // Preserve leading punctuation as text when opening a report in a spreadsheet.
  if (/^\s*[=+\-@\t\r\n]/.test(text)) text = "'" + text;
  return '"' + text.replaceAll('"', '""') + '"';
}

export function taskCsv(tasks) {
  const header = ['Title', 'Description', 'Status', 'Priority', 'Due date', 'Assignee'];
  const rows = tasks.map(task => [
    task.title, task.description, STATUSES[task.status], PRIORITIES[task.priority || 'MEDIUM'],
    task.dueDate, task.ownerName
  ]);
  return [header, ...rows].map(row => row.map(quote).join(',')).join('\r\n');
}

import { useEffect, useMemo, useState } from 'react';
import {
  LayoutDashboard, CheckCircle2, Clock3, Plus, LogOut, Trash2, LockKeyhole,
  ClipboardList, AlertCircle, FolderKanban, Users, Search, CalendarDays,
  LayoutGrid, List, ChevronRight, Download, Pencil, X, ShieldCheck, Menu, RefreshCw
} from 'lucide-react';

const API = import.meta.env.VITE_API_URL || 'http://localhost:8080';
const STATUSES = { TODO: 'To do', IN_PROGRESS: 'In progress', DONE: 'Done' };
const PRIORITIES = { LOW: 'Low', MEDIUM: 'Medium', HIGH: 'High', URGENT: 'Urgent' };
const ROLE = { EMPLOYEE: 'Employee', MANAGER: 'Manager', ADMIN: 'Admin' };
const EMPTY_TASK = { title: '', description: '', dueDate: '', status: 'TODO', priority: 'MEDIUM', ownerId: '' };

async function request(path, token = '', method = 'GET', body, signal) {
  const r = await fetch(API + path, {
    method, signal,
    headers: { ...(body ? { 'Content-Type': 'application/json' } : {}), ...(token ? { Authorization: 'Bearer ' + token } : {}) },
    body: body ? JSON.stringify(body) : undefined
  });
  if (!r.ok) {
    let data = {};
    try { data = await r.json(); } catch {}
    const error = new Error(data.error || ('Request failed (' + r.status + ')'));
    error.status = r.status;
    throw error;
  }
  if (r.status === 204) return null;
  return r.json();
}

const initials = name => (name || 'User').trim().split(/\s+/).slice(0, 2).map(s => s[0]).join('').toUpperCase();
function today() {
  const d = new Date();
  return [d.getFullYear(), String(d.getMonth() + 1).padStart(2, '0'), String(d.getDate()).padStart(2, '0')].join('-');
}
const isOverdue = t => t.status !== 'DONE' && t.dueDate && t.dueDate < today();
const taskPayload = t => ({
  title: t.title.trim(), description: t.description || '', dueDate: t.dueDate || null,
  status: t.status, priority: t.priority || 'MEDIUM',
  ...(t.ownerId ? { ownerId: Number(t.ownerId) } : {})
});

function Avatar({ name, small = false }) {
  return <span className={'avatar' + (small ? ' small' : '')}>{initials(name)}</span>;
}

function Auth({ onLogin }) {
  const [register, setRegister] = useState(false);
  const [form, setForm] = useState({ email: '', password: '', fullName: '' });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  function field(name, value) { setForm(f => ({ ...f, [name]: value })); }
  async function submit(e) {
    e.preventDefault(); setBusy(true); setError('');
    try {
      const payload = register ? form : { email: form.email, password: form.password };
      const data = await request('/api/auth/' + (register ? 'register' : 'login'), '', 'POST', payload);
      setForm(f => ({ ...f, password: '' }));
      onLogin(data.accessToken, data.user);
    } catch (e) { setError(e.message); } finally { setBusy(false); }
  }
  return <div className="auth-shell">
    <section className="auth-brand">
      <div className="brand"><CheckCircle2 size={30}/> TaskFlow <span>Pro</span></div>
      <div className="auth-copy">
        <p className="eyebrow light">YOUR TEAM, IN SYNC</p>
        <h1>Make work<br/>move forward.</h1>
        <p>Plan projects, stay on top of deadlines, and bring your team's work together in one secure workspace.</p>
        <div className="preview-board">
          {['Plan', 'Build', 'Deliver'].map((x, i) => <div key={x}><span className={'preview-dot dot-' + i}/>{x}<span className="preview-line"/></div>)}
        </div>
      </div>
      <span className="auth-foot">Built for focused teams.</span>
    </section>
    <section className="auth-side">
      <form className="auth-card" onSubmit={submit}>
        <span className="feature-icon"><LockKeyhole size={23}/></span>
        <h2>{register ? 'Create your account' : 'Welcome back'}</h2>
        <p className="muted">{register ? 'Start with a personal workspace. Join a team when invited.' : 'Sign in to your TaskFlow workspace.'}</p>
        {register && <label>Full name<input autoComplete="name" value={form.fullName} onChange={e => field('fullName', e.target.value)} maxLength={255} placeholder="Alex Johnson" required/></label>}
        <label>Email address<input type="email" autoComplete="email" value={form.email} onChange={e => field('email', e.target.value)} maxLength={255} placeholder="you@company.com" required/></label>
        <label>Password<input type="password" autoComplete={register ? 'new-password' : 'current-password'} value={form.password} onChange={e => field('password', e.target.value)} minLength={register ? 8 : 1} maxLength={72} placeholder="Enter your password" required/></label>
        {error && <div className="error" role="alert"><AlertCircle size={17}/>{error}</div>}
        <button className="primary wide" disabled={busy}>{busy ? 'Please wait…' : register ? 'Create account' : 'Sign in'}<ChevronRight size={17}/></button>
        <p className="switch">{register ? 'Already have an account?' : 'New to TaskFlow?'} <button type="button" className="link-button" onClick={() => { setRegister(!register); setError(''); }}>{register ? 'Sign in' : 'Create account'}</button></p>
      </form>
    </section>
  </div>;
}

function Stats({ tasks }) {
  const completed = tasks.filter(t => t.status === 'DONE').length;
  const items = [
    { label: 'Total tasks', value: tasks.length, icon: ClipboardList, color: 'violet', detail: 'In this workspace' },
    { label: 'In progress', value: tasks.filter(t => t.status === 'IN_PROGRESS').length, icon: Clock3, color: 'blue', detail: 'Currently active' },
    { label: 'Completed', value: completed, icon: CheckCircle2, color: 'green', detail: tasks.length ? Math.round(completed / tasks.length * 100) + '% of total' : 'No tasks yet' },
    { label: 'Overdue', value: tasks.filter(isOverdue).length, icon: CalendarDays, color: 'amber', detail: 'Needs attention' }
  ];
  return <section className="stats">{items.map(({ label, value, icon: Icon, color, detail }) => <article className="stat" key={label}><span className={'stat-icon ' + color}><Icon size={20}/></span><span className="stat-label">{label}</span><strong>{value}</strong><small>{detail}</small></article>)}</section>;
}

function TaskCard({ task, team, editable, onStatus, onEdit, onDelete, busy }) {
  return <article className="task-card">
    <div className="task-top"><span className={'priority ' + (task.priority || 'MEDIUM').toLowerCase()}><i/>{PRIORITIES[task.priority || 'MEDIUM']}</span>
      {editable && <div className="task-actions"><button className="icon-button" title="Edit task" aria-label={'Edit ' + task.title} onClick={() => onEdit(task)} disabled={busy}><Pencil size={15}/></button><button className="icon-button danger" title="Delete task" aria-label={'Delete ' + task.title} onClick={() => onDelete(task)} disabled={busy}><Trash2 size={15}/></button></div>}
    </div>
    <h3>{task.title}</h3>
    {task.description && <p>{task.description}</p>}
    <div className="task-meta">
      <span className={isOverdue(task) ? 'overdue' : ''}><CalendarDays size={14}/>{task.dueDate || 'No deadline'}</span>
      {team && <span title={task.ownerName}><Avatar name={task.ownerName} small/>{task.ownerName}</span>}
    </div>
    <select className={'status-select ' + task.status.toLowerCase()} aria-label={'Status of ' + task.title} disabled={busy} value={task.status} onChange={e => onStatus(task, e.target.value)}>{Object.entries(STATUSES).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select>
  </article>;
}

function TaskForm({ task, members, team, busy, error, onClose, onSave }) {
  const [form, setForm] = useState({ ...EMPTY_TASK, ...task, ownerId: task.ownerId || members[0]?.id || '', dueDate: task.dueDate || '' });
  function field(name, value) { setForm(f => ({ ...f, [name]: value })); }
  return <div className="modal-backdrop" onMouseDown={e => { if (e.target === e.currentTarget && !busy) onClose(); }}>
    <form className="modal" aria-label={task.id ? 'Edit task' : 'New task'} onSubmit={e => { e.preventDefault(); onSave(form); }}>
      <div className="modal-head"><div><h2>{task.id ? 'Edit task' : 'Create task'}</h2><p className="muted">Organize the details before you start.</p></div><button type="button" className="icon-button" aria-label="Close" onClick={onClose} disabled={busy}><X size={21}/></button></div>
      <label>Task title<input autoFocus maxLength={255} required value={form.title} onChange={e => field('title', e.target.value)} placeholder="e.g. Design the login screen"/></label>
      <label>Description<textarea maxLength={2000} rows={4} value={form.description} onChange={e => field('description', e.target.value)} placeholder="What needs to be done?"/></label>
      {team && <label>Assign to<select value={form.ownerId} required onChange={e => field('ownerId', e.target.value)}><option value="">Choose member</option>{members.map(m => <option key={m.id} value={m.id}>{m.fullName} ({m.email})</option>)}</select></label>}
      <div className="form-grid"><label>Priority<select value={form.priority} onChange={e => field('priority', e.target.value)}>{Object.entries(PRIORITIES).map(([k,v]) => <option key={k} value={k}>{v}</option>)}</select></label><label>Due date<input type="date" value={form.dueDate} onChange={e => field('dueDate', e.target.value)}/></label></div>
      <label>Status<select value={form.status} onChange={e => field('status', e.target.value)}>{Object.entries(STATUSES).map(([k,v]) => <option key={k} value={k}>{v}</option>)}</select></label>
      {error && <div className="error" role="alert"><AlertCircle size={17}/>{error}</div>}
      <div className="modal-actions"><button className="secondary" type="button" onClick={onClose} disabled={busy}>Cancel</button><button className="primary" disabled={busy}>{busy ? 'Saving…' : (task.id ? 'Save changes' : 'Create task')}</button></div>
    </form>
  </div>;
}

function ProjectForm({ busy, error, onClose, onSave }) {
  const [name, setName] = useState(''), [description, setDescription] = useState('');
  return <div className="modal-backdrop"><form className="modal" onSubmit={e => { e.preventDefault(); onSave({ name: name.trim(), description }); }}>
    <div className="modal-head"><div><h2>Create a project</h2><p className="muted">Give your team a shared space for their tasks.</p></div><button type="button" className="icon-button" onClick={onClose} aria-label="Close" disabled={busy}><X size={21}/></button></div>
    <label>Project name<input autoFocus maxLength={120} required value={name} onChange={e => setName(e.target.value)} placeholder="e.g. Product launch"/></label>
    <label>Description<textarea maxLength={1000} rows={4} value={description} onChange={e => setDescription(e.target.value)} placeholder="What is the team working on?"/></label>
    {error && <div className="error" role="alert"><AlertCircle size={17}/>{error}</div>}
      <div className="modal-actions"><button className="secondary" type="button" disabled={busy} onClick={onClose}>Cancel</button><button className="primary" disabled={busy}>{busy ? 'Creating…' : 'Create project'}</button></div>
  </form></div>;
}

function csvExport(tasks) {
  const safe = val => {
    let s = String(val ?? '');
    if (/^[\s]*[=+\-@\t\r]/.test(s)) s = "'" + s;
    return '"' + s.replaceAll('"', '""') + '"';
  };
  const rows = [['Title','Description','Status','Priority','Due date','Assignee'],
    ...tasks.map(t => [t.title,t.description,STATUSES[t.status],PRIORITIES[t.priority || 'MEDIUM'],t.dueDate,t.ownerName])];
  const url = URL.createObjectURL(new Blob([rows.map(row => row.map(safe).join(',')).join('\r\n')], {type:'text/csv;charset=utf-8'}));
  const a = document.createElement('a'); a.href = url; a.download = 'taskflow-report.csv'; a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function Workspace({ token, initialUser, onLogout }) {
  const [user, setUser] = useState(initialUser);
  const [section, setSection] = useState('personal'), [projects, setProjects] = useState([]);
  const [personal, setPersonal] = useState([]), [details, setDetails] = useState(null), [directory, setDirectory] = useState([]);
  const [revision, setRevision] = useState(0), [error, setError] = useState(''), [loading, setLoading] = useState(true), [busy, setBusy] = useState(false);
  const [query, setQuery] = useState(''), [statusFilter, setStatusFilter] = useState('ALL'), [priorityFilter, setPriorityFilter] = useState('ALL'), [view, setView] = useState('board');
  const [taskForm, setTaskForm] = useState(null), [projectForm, setProjectForm] = useState(false);
  const [memberEmail, setMemberEmail] = useState(''), [menu, setMenu] = useState(false), [showMembers, setShowMembers] = useState(false);

  const team = section.startsWith('project:');
  const projectId = team ? section.split(':')[1] : null;
  const admin = section === 'admin';
  const activeDetail = details && String(details.project.id) === projectId ? details : null;
  const tasks = team ? (activeDetail?.tasks || []) : personal;
  const canManage = !team || !!activeDetail?.project.canManage;
  const leader = user && ['ADMIN','MANAGER'].includes(user.role);

  function fail(e) {
    if (e.name === 'AbortError') return;
    if (e.status === 401) { onLogout('Your session expired. Please sign in again.'); return; }
    setError(e.message);
  }
  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    setLoading(true);
    const call = p => request(p, token, 'GET', undefined, signal);
    async function load() {
      try {
        const [me, projectList, ownTasks] = await Promise.all([call('/api/auth/me'), call('/api/projects'), call('/api/tasks')]);
        if (signal.aborted) return;
        setUser(me); setProjects(projectList); setPersonal(ownTasks);
        if (team) {
          if (!projectList.some(p => String(p.id) === projectId)) {
            setSection('personal'); setError('You no longer have access to this project.'); return;
          }
          const data = await call('/api/projects/' + projectId);
          if (!signal.aborted) setDetails(data);
        } else if (admin) {
          if (me.role !== 'ADMIN') { setSection('personal'); return; }
          const data = await call('/api/admin/users');
          if (!signal.aborted) setDirectory(data);
        }
      } catch (e) { if (!signal.aborted) fail(e); }
      finally { if (!signal.aborted) setLoading(false); }
    }
    load();
    return () => controller.abort();
  }, [token, section, revision]);

  function navigate(next) {
    if (busy) return;
    if (next === section) { setMenu(false); return; }
    setSection(next); setQuery(''); setStatusFilter('ALL'); setPriorityFilter('ALL');
    setError(''); setTaskForm(null); setShowMembers(false); setMemberEmail(''); setMenu(false);
    setDetails(null); setDirectory([]); setLoading(true);
  }
  async function mutate(fn, after) {
    if (busy) return;
    setBusy(true); setError('');
    try { const result = await fn(); after?.(result); setRevision(r => r + 1); }
    catch (e) { fail(e); }
    finally { setBusy(false); }
  }
  const call = (path, method, body) => request(path, token, method, body);
  const base = team ? '/api/projects/' + projectId + '/tasks' : '/api/tasks';
  const filtered = useMemo(() => tasks.filter(t =>
    (statusFilter === 'ALL' || t.status === statusFilter) &&
    (priorityFilter === 'ALL' || (t.priority || 'MEDIUM') === priorityFilter) &&
    (t.title + ' ' + (t.description || '') + ' ' + (t.ownerName || '')).toLowerCase().includes(query.trim().toLowerCase())
  ), [tasks, query, statusFilter, priorityFilter]);

  function openTask(task) { setError(''); setTaskForm(task); }
  function openProject() { setError(''); setProjectForm(true); setMenu(false); }
  function saveTask(form) {
    mutate(() => call(base + (form.id ? '/' + form.id : ''), form.id ? 'PUT' : 'POST', taskPayload(form)), () => setTaskForm(null));
  }
  function updateStatus(t, status) {
    mutate(() => call(base + '/' + t.id + (team ? '/status' : ''), 'PUT', team ? {status} : taskPayload({...t, status})));
  }
  function deleteTask(t) {
    if (window.confirm('Delete "' + t.title + '"? This cannot be undone.')) mutate(() => call(base + '/' + t.id, 'DELETE'));
  }
  function saveProject(form) {
    mutate(() => call('/api/projects', 'POST', form), p => {setProjectForm(false); setSection('project:' + p.id); setDetails(null); setQuery(''); setStatusFilter('ALL'); setPriorityFilter('ALL'); setShowMembers(true);});
  }

  const title = admin ? 'Team administration' : team ? (activeDetail?.project.name || 'Project') : 'Personal workspace';
  const subtitle = admin ? 'Manage employee and manager access.' : team ? (activeDetail?.project.description || 'Track your project work in one place.') : 'Plan your own work and keep every deadline in view.';
  const card = task => <TaskCard key={task.id} task={task} team={team} editable={canManage} onStatus={updateStatus} onEdit={openTask} onDelete={deleteTask} busy={busy}/>;

  return <div className="app">
    {menu && <button className="nav-overlay" aria-label="Close navigation" onClick={() => setMenu(false)}/>}
    <aside className={menu ? 'sidebar open' : 'sidebar'}>
      <div className="brand"><CheckCircle2 size={27}/> TaskFlow <span>Pro</span></div>
      <span className="nav-label">WORKSPACE</span>
      <button className={'nav-item ' + (section === 'personal' ? 'selected' : '')} onClick={() => navigate('personal')}><LayoutDashboard size={19}/> My workspace <b>{personal.length}</b></button>
      <div className="nav-label project-label">PROJECTS {leader && <button title="New project" aria-label="New project" className="icon-button" onClick={openProject} disabled={busy}><Plus size={17}/></button>}</div>
      <div className="project-nav">
        {projects.length ? projects.map(p => <button className={'nav-item project-item ' + (section === 'project:' + p.id ? 'selected' : '')} key={p.id} disabled={busy} onClick={() => navigate('project:' + p.id)}><FolderKanban size={18}/><span>{p.name}</span></button>) : <p className="nav-hint">No team projects yet.</p>}
      </div>
      {user?.role === 'ADMIN' && <><div className="nav-label">ADMINISTRATION</div><button className={'nav-item ' + (admin ? 'selected' : '')} onClick={() => navigate('admin')}><ShieldCheck size={19}/> User management</button></>}
      <div className="sidebar-footer"><Avatar name={user?.fullName}/><div><strong>{user?.fullName || 'User'}</strong><small>{ROLE[user?.role] || 'Employee'}</small></div><button className="icon-button" title="Sign out" aria-label="Sign out" disabled={busy} onClick={() => onLogout('')}><LogOut size={19}/></button></div>
    </aside>
    <main>
      <header className="topbar">
        <div className="breadcrumbs"><button className="icon-button mobile-menu" aria-label="Toggle navigation" onClick={() => setMenu(!menu)}><Menu size={23}/></button><span>Workspace</span><ChevronRight size={14}/><strong>{title}</strong></div>
        <div className="top-right"><button className="icon-button" aria-label="Refresh workspace" title="Refresh workspace" disabled={busy || loading} onClick={() => { setError(''); setRevision(r => r + 1); }}><RefreshCw size={18}/></button><span className="role-pill"><ShieldCheck size={14}/>{ROLE[user?.role] || 'Employee'}</span><Avatar name={user?.fullName}/></div>
      </header>
      <div className="main-content">
        <div className="page-heading"><div><h1>{title}</h1><p>{subtitle}</p></div>
          <div className="heading-actions">
            {team && activeDetail?.project.canManage && <button className="secondary" onClick={() => setShowMembers(!showMembers)} disabled={busy}><Users size={17}/> Members ({activeDetail.project.memberCount})</button>}
            {!admin && !loading && canManage && <button className="primary" onClick={() => openTask({...EMPTY_TASK})} disabled={busy}><Plus size={18}/> New task</button>}
            {!team && !admin && leader && <button className="secondary" onClick={openProject} disabled={busy}><FolderKanban size={17}/> New project</button>}
          </div>
        </div>
        {error && !taskForm && !projectForm && <div className="error banner" role="alert"><AlertCircle size={18}/><span>{error}</span><button className="icon-button" aria-label="Dismiss error" onClick={() => setError('')}><X size={17}/></button></div>}
        {loading ? <div className="loading" role="status"><span className="spinner"/> Loading workspace…</div> : admin ? <section className="panel users-panel">
          <div className="panel-heading"><h2>Registered users</h2><span className="muted">{directory.length} accounts</span></div>
          <div className="table-wrap"><table><thead><tr><th>Name</th><th>Email</th><th>Role</th></tr></thead><tbody>{directory.map(u => <tr key={u.id}><td><div className="table-name"><Avatar name={u.fullName} small/>{u.fullName}</div></td><td>{u.email}</td><td>{u.role === 'ADMIN' ? <span className="role-pill"><ShieldCheck size={14}/> Administrator</span> : <select aria-label={'Role for ' + u.fullName} value={u.role} disabled={busy} onChange={e => mutate(() => call('/api/admin/users/' + u.id + '/role', 'PUT', {role:e.target.value}))}><option value="EMPLOYEE">Employee</option><option value="MANAGER">Manager</option></select>}</td></tr>)}</tbody></table></div>
        </section> : <>
          <Stats tasks={tasks}/>
          {team && showMembers && activeDetail?.project.canManage && <section className="panel members-panel">
            <div className="panel-heading"><div><h2>Project members</h2><p className="muted">Add an existing TaskFlow account by email.</p></div><button className="icon-button" aria-label="Close members" onClick={() => setShowMembers(false)}><X size={19}/></button></div>
            <form className="member-form" onSubmit={e => { e.preventDefault(); mutate(() => call('/api/projects/' + projectId + '/members', 'POST', {email:memberEmail}), () => setMemberEmail('')); }}><input aria-label="Member email" type="email" required placeholder="teammate@company.com" value={memberEmail} onChange={e => setMemberEmail(e.target.value)}/><button className="primary" disabled={busy}><Plus size={17}/> Add member</button></form>
            <div className="member-list">{activeDetail.members.map(m => <div className="member-row" key={m.id}><Avatar name={m.fullName} small/><div><strong>{m.fullName}</strong><small>{m.email}</small></div><span className="muted">{m.id === activeDetail.project.managerId ? 'Owner' : ROLE[m.role]}</span>{m.id !== activeDetail.project.managerId && <button className="icon-button danger" title="Remove member" aria-label={'Remove ' + m.fullName} disabled={busy} onClick={() => { if (window.confirm('Remove ' + m.fullName + ' from this project?')) mutate(() => call('/api/projects/' + projectId + '/members/' + m.id, 'DELETE')); }}><Trash2 size={16}/></button>}</div>)}</div>
          </section>}
          <div className="board-heading"><div><h2>{team && !canManage ? 'Assigned to me' : 'Task board'}</h2><p className="muted">{filtered.length} of {tasks.length} tasks</p></div><div className="board-actions"><button className="secondary" onClick={() => csvExport(filtered)} disabled={!filtered.length}><Download size={16}/> Export CSV</button><div className="view-switch"><button title="Board view" aria-label="Board view" aria-pressed={view === 'board'} className={view === 'board' ? 'active' : ''} onClick={() => setView('board')}><LayoutGrid size={18}/></button><button title="List view" aria-label="List view" aria-pressed={view === 'list'} className={view === 'list' ? 'active' : ''} onClick={() => setView('list')}><List size={18}/></button></div></div></div>
          <div className="filters"><div className="searchbox"><Search size={18}/><input aria-label="Search tasks" placeholder="Search tasks..." value={query} onChange={e => setQuery(e.target.value)}/></div><select aria-label="Filter by status" value={statusFilter} onChange={e => setStatusFilter(e.target.value)}><option value="ALL">All statuses</option>{Object.entries(STATUSES).map(([k,v]) => <option key={k} value={k}>{v}</option>)}</select><select aria-label="Filter by priority" value={priorityFilter} onChange={e => setPriorityFilter(e.target.value)}><option value="ALL">All priorities</option>{Object.entries(PRIORITIES).map(([k,v]) => <option key={k} value={k}>{v}</option>)}</select></div>
          {view === 'board' ? <div className="board">{Object.entries(STATUSES).map(([key, label]) => {
            const column = filtered.filter(t => t.status === key);
            return <section className="board-column" key={key}><div className="column-head"><span className={'column-dot ' + key.toLowerCase()}/><h3>{label}</h3><span className="count">{column.length}</span>{canManage && <button className="icon-button" aria-label={'Add ' + label + ' task'} onClick={() => openTask({...EMPTY_TASK, status:key})} disabled={busy}><Plus size={18}/></button>}</div><div className="column-cards">{column.length ? column.map(card) : <div className="column-empty">No tasks</div>}</div></section>;
          })}</div> : <div className="list-grid">{filtered.length ? filtered.map(card) : <div className="empty"><ClipboardList size={34}/><h3>No matching tasks</h3><p>Try a different search or create a task.</p></div>}</div>}
        </>}
      </div>
    </main>
    {taskForm && <TaskForm task={taskForm} members={activeDetail?.members || []} team={team} busy={busy} error={error} onClose={() => { setTaskForm(null); setError(''); }} onSave={saveTask}/>}
    {projectForm && <ProjectForm busy={busy} error={error} onClose={() => { setProjectForm(false); setError(''); }} onSave={saveProject}/>}
  </div>;
}

export default function App() {
  const [session, setSession] = useState(null), [notice, setNotice] = useState('');
  function login(token, user) { setNotice(''); setSession({token, user}); }
  function logout(message) { setSession(null); setNotice(message); }
  return session ? <Workspace token={session.token} initialUser={session.user} onLogout={logout}/> : <>{notice && <div className="session-notice" role="status">{notice}</div>}<Auth onLogin={login}/></>;
}

import test from 'node:test';
import assert from 'node:assert/strict';
import { filterTasks, taskCsv } from '../src/taskReport.mjs';

const board = [
  { title: 'QA, "phase 2"', description: 'One\nTwo', ownerName: 'Mira', status: 'TODO', priority: 'HIGH' },
  { title: 'Merge release', description: 'Check QA', ownerName: 'Kai', status: 'DONE' },
  { title: 'Fix search', status: 'TODO', priority: 'LOW' }
];

test('combines query, status and priority and only exports matching rows', () => {
  const visible = filterTasks(board, { query: ' QA ', status: 'TODO', priority: 'HIGH' });
  assert.deepEqual(visible, [board[0]]);
  assert.equal(taskCsv(visible).split('\r\n')[1], '"QA, ""phase 2""","One\nTwo","To do","High","","Mira"');
  assert.doesNotMatch(taskCsv(visible), /Merge release|Fix search/);
});

test('search includes assignees and descriptions regardless of case', () => {
  assert.deepEqual(filterTasks(board, { query: 'MIRA' }), [board[0]]);
  assert.deepEqual(filterTasks(board, { query: 'check' }), [board[1]]);
});

test('missing priority defaults to medium in the view and export', () => {
  const result = filterTasks(board, { priority: 'MEDIUM' });
  assert.deepEqual(result, [board[1]]);
  assert.match(taskCsv(result), /"Done","Medium"/);
});

test('no matches produces a header only', () => {
  assert.equal(taskCsv(filterTasks(board, { query: 'no such task' })),
    '"Title","Description","Status","Priority","Due date","Assignee"');
});

test('prefixes formula-like spreadsheet input while preserving Unicode', () => {
  for (const title of ['=1+1', ' +1', '-5', '@name', '\tHello']) {
    assert.ok(taskCsv([{title, ownerName: 'जया'}]).includes('"' + "'" + title + '"'));
  }
  assert.match(taskCsv([{ title: 'Plan', ownerName: 'जया' }]), /"जया"$/);
});

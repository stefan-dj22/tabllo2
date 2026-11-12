// Merge by version so delayed HTTP responses or broker events cannot roll back a card.
export function mergeTask(tasks, incoming) {
  const old = tasks.find((t) => t.id === incoming.id);
  if (old && old.version >= incoming.version) return tasks;
  return old
    ? tasks.map((t) => (t.id === incoming.id ? incoming : t))
    : [...tasks, incoming];
}
export function mergeSnapshot(snapshot, live) {
  return live.reduce((result, t) => mergeTask(result, t), snapshot);
}

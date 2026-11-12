import React, { useCallback, useEffect, useRef, useState } from "react";
import { Client } from "@stomp/stompjs";
import {
  ArrowLeft,
  ArrowRight,
  Check,
  Columns3,
  Plus,
  RefreshCw,
  Search,
  Users,
} from "lucide-react";
import { api } from "./api";
import { mergeTask, mergeSnapshot } from "./taskState";
import { Avatar, Modal, phases, priorities } from "./components";
import { InviteForm, TaskForm } from "./forms";
const nextPhases = {
  TODO: ["IN_PROGRESS"],
  IN_PROGRESS: ["TODO", "DONE"],
  DONE: ["IN_PROGRESS"],
};
export default function Board({ id, user, report, handleError }) {
  const [board, setBoard] = useState(null),
    [connected, setConnected] = useState(false),
    [modal, setModal] = useState(null),
    [busy, setBusy] = useState(null),
    [filter, setFilter] = useState("all"),
    [query, setQuery] = useState("");
  const active = useRef(true);
  const refresh = useCallback(async () => {
    const next = await api("/tables/" + id);
    if (active.current)
      setBoard((prev) => ({
        ...next,
        tasks: mergeSnapshot(next.tasks, prev?.tasks || []),
      }));
  }, [id]);
  useEffect(() => {
    let disposed = false;
    active.current = true;
    refresh().catch(handleError);
    const client = new Client({
      brokerURL:
        (location.protocol === "https:" ? "wss://" : "ws://") +
        location.host +
        "/ws",
      connectHeaders: {
        Authorization: "Bearer " + sessionStorage.getItem("tabllo-token"),
      },
      reconnectDelay: 2000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
      onConnect: () => {
        const receipt = "table-" + id + "-" + Date.now();
        // Subscribe first, then fetch: no gap between the snapshot and live events.
        client.watchForReceipt(receipt, () =>
          refresh()
            .then(() => {
              if (!disposed) setConnected(true);
            })
            .catch(handleError),
        );
        client.subscribe(
          "/topic/tables/" + id,
          (message) => {
            const event = JSON.parse(message.body);
            if (event.tableId === id && !disposed)
              setBoard((prev) =>
                prev
                  ? { ...prev, tasks: mergeTask(prev.tasks, event.task) }
                  : prev,
              );
          },
          { receipt },
        );
      },
      onWebSocketClose: () => {
        if (!disposed) setConnected(false);
      },
      onStompError: () => {
        if (!disposed) {
          setConnected(false);
          report("Veza se obnavlja. Ako potraje, osvežite prikaz.");
        }
      },
    });
    client.activate();
    return () => {
      disposed = true;
      active.current = false;
      client.deactivate();
    };
  }, [id, refresh, handleError, report]);
  async function command(task, type, value) {
    setBusy(task.id);
    try {
      const changed = await api(
        "/tables/" + id + "/tasks/" + task.id + "/commands",
        { method: "POST", body: { type, version: task.version, ...value } },
      );
      setBoard((prev) => ({ ...prev, tasks: mergeTask(prev.tasks, changed) }));
    } catch (err) {
      if (err.current)
        setBoard((prev) => ({
          ...prev,
          tasks: mergeTask(prev.tasks, err.current),
        }));
      handleError(err);
    } finally {
      setBusy(null);
    }
  }
  if (!board)
    return (
      <div className="loading">
        <RefreshCw size={22} />
        <p>Učitavanje table…</p>
        <button
          className="secondary"
          onClick={() => refresh().catch(handleError)}
        >
          Pokušaj ponovo
        </button>
      </div>
    );
  const creator = board.role === "CREATOR",
    done = board.tasks.filter((t) => t.phase === "DONE").length;
  const visible = board.tasks.filter(
    (t) =>
      (filter === "all" || t.assigneeId === user.id) &&
      t.title.toLowerCase().includes(query.toLowerCase()),
  );
  return (
    <div className="board-content">
      <div className="page-heading">
        <div>
          <span className="eyebrow">ZAJEDNO DO CILJA</span>
          <h1>{board.name}</h1>
          <p className="muted">Jasna zaduženja. Vidljiv napredak. Jedan tim.</p>
        </div>
        {creator && (
          <button className="primary" onClick={() => setModal("task")}>
            <Plus size={18} />
            Novi zadatak
          </button>
        )}
      </div>
      <div className="board-meta">
        <div className="avatars">
          {board.participants.map((p) => (
            <Avatar key={p.id} name={p.name} small />
          ))}
        </div>
        <span>{board.participants.length} učesnika</span>
        <span className="divider" />
        <span className="role-badge">{creator ? "Creator" : "Member"}</span>
        {creator && (
          <button className="text-button" onClick={() => setModal("invite")}>
            <Users size={16} />
            Pozovi u tim
          </button>
        )}
        <span
          className={"connection " + (connected ? "online" : "")}
          role="status"
        >
          <i />
          {connected ? "Promene uživo" : "Povezivanje…"}
        </span>
      </div>
      <div className="board-toolbar">
        <div className="tabs">
          <button
            className={filter === "all" ? "active" : ""}
            onClick={() => setFilter("all")}
          >
            <Columns3 size={16} />
            Svi zadaci <span>{board.tasks.length}</span>
          </button>
          <button
            className={filter === "mine" ? "active" : ""}
            onClick={() => setFilter("mine")}
          >
            Moji zadaci
          </button>
        </div>
        <div className="toolbar-right">
          <label className="search">
            <Search size={16} />
            <input
              aria-label="Pretraži zadatke"
              placeholder="Pretraži zadatke…"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
          </label>
          <button
            className="icon-button"
            aria-label="Osveži tablu"
            onClick={() => refresh().catch(handleError)}
          >
            <RefreshCw size={17} />
          </button>
        </div>
      </div>
      <div className="kanban">
        {board.lists.map((list) => (
          <section
            key={list.id}
            className={"column phase-" + list.phase}
            data-testid={"column-" + list.phase}
          >
            <header>
              <h2>
                <span className="phase-dot" />
                {phases[list.phase]}
                <span className="count">
                  {visible.filter((t) => t.listId === list.id).length}
                </span>
              </h2>
              {creator && list.phase === "TODO" && (
                <button
                  className="icon-button"
                  aria-label="Dodaj u To Do"
                  onClick={() => setModal("task")}
                >
                  <Plus size={17} />
                </button>
              )}
            </header>
            <div className="column-body">
              {visible
                .filter((t) => t.listId === list.id)
                .map((task) => (
                  <TaskCard
                    key={task.id}
                    task={task}
                    board={board}
                    user={user}
                    busy={busy === task.id}
                    command={command}
                  />
                ))}
              {!visible.some((t) => t.listId === list.id) && (
                <div className="empty-column">
                  <span>
                    {list.phase === "DONE" ? (
                      <Check size={22} />
                    ) : (
                      <Columns3 size={22} />
                    )}
                  </span>
                  <p>
                    {list.phase === "DONE"
                      ? "Sledeća mala pobeda čeka ovde."
                      : "Prostor za sledeći korak."}
                  </p>
                </div>
              )}
              {creator && list.phase === "TODO" && (
                <button className="add-card" onClick={() => setModal("task")}>
                  <Plus size={16} />
                  Dodaj zadatak
                </button>
              )}
            </div>
          </section>
        ))}
      </div>
      <footer className="board-footer">
        <span>
          <span className="progress-track">
            <i
              style={{
                width:
                  (board.tasks.length ? (done / board.tasks.length) * 100 : 0) +
                  "%",
              }}
            />
          </span>
          {done} od {board.tasks.length} zadataka završeno
        </span>
        <span>Svaki korak se računa.</span>
      </footer>
      {modal === "task" && (
        <Modal title="Šta je sledeći korak?" close={() => setModal(null)}>
          <TaskForm
            board={board}
            create={async (values) => {
              const task = await api("/tables/" + id + "/tasks", {
                method: "POST",
                body: values,
              });
              setBoard((prev) => ({
                ...prev,
                tasks: mergeTask(prev.tasks, task),
              }));
              setModal(null);
            }}
            handleError={handleError}
          />
        </Modal>
      )}
      {modal === "invite" && (
        <Modal title="Zajedno je lakše" close={() => setModal(null)}>
          <InviteForm
            tableId={id}
            report={report}
            handleError={handleError}
            close={() => setModal(null)}
          />
        </Modal>
      )}
    </div>
  );
}
export function TaskCard({ task, board, user, busy, command }) {
  const creator = board.role === "CREATOR",
    mine = task.assigneeId === user.id,
    assignee = board.participants.find((p) => p.id === task.assigneeId);
  return (
    <article
      className={"task-card " + (mine ? "my-task" : "")}
      data-testid={"task-" + task.id}
    >
      <div className="card-top">
        <span className={"pill " + task.priority.toLowerCase()}>
          <i />
          {priorities[task.priority]}
        </span>
        <span className="card-number">#{String(task.id).padStart(3, "0")}</span>
      </div>
      <h3>{task.title}</h3>
      <div className="assignee">
        <Avatar name={assignee?.name || "Učesnik"} small />
        <span>{assignee?.name || "Učesnik"}</span>
        {mine && <span className="mine-label">Moj zadatak</span>}
      </div>
      {creator && (
        <div className="card-edit">
          <label>
            Prioritet
            <select
              aria-label="Prioritet"
              value={task.priority}
              disabled={busy}
              onChange={(e) =>
                command(task, "PRIORITY", { priority: e.target.value })
              }
            >
              {Object.entries(priorities).map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
          </label>
          <label>
            Zaduženje
            <select
              aria-label="Zaduženje"
              value={task.assigneeId}
              disabled={busy}
              onChange={(e) =>
                command(task, "ASSIGN", { assigneeId: Number(e.target.value) })
              }
            >
              {board.participants.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </select>
          </label>
        </div>
      )}
      {(creator || mine) && (
        <div className="card-actions">
          {nextPhases[task.phase].map((phase) => (
            <button
              disabled={busy}
              key={phase}
              aria-label={"Pomeri u " + phases[phase]}
              onClick={() => command(task, "MOVE", { phase })}
            >
              {phase === "TODO" || task.phase === "DONE" ? (
                <ArrowLeft size={13} />
              ) : null}
              {phases[phase]}
              {phase !== "TODO" && task.phase !== "DONE" ? (
                <ArrowRight size={13} />
              ) : null}
            </button>
          ))}
        </div>
      )}
    </article>
  );
}

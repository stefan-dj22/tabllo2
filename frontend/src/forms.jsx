import React, { useEffect, useState } from "react";
import { ArrowRight, Plus } from "lucide-react";
import { api } from "./api";
import { priorities } from "./components";
export function TaskForm({ board, create, handleError }) {
  const [busy, setBusy] = useState(false);
  return (
    <form
      onSubmit={async (e) => {
        e.preventDefault();
        const data = Object.fromEntries(new FormData(e.currentTarget));
        setBusy(true);
        try {
          await create({ ...data, assigneeId: Number(data.assigneeId) });
        } catch (err) {
          handleError(err);
        } finally {
          setBusy(false);
        }
      }}
    >
      <p className="muted">Zadatak će biti dodat u To Do.</p>
      <label>
        Naziv zadatka
        <input
          name="title"
          maxLength={200}
          placeholder="Npr. Pripremiti prvi predlog"
          required
          autoFocus
        />
      </label>
      <label>
        Odgovorna osoba
        <select name="assigneeId">
          {board.participants.map((p) => (
            <option value={p.id} key={p.id}>
              {p.name}
            </option>
          ))}
        </select>
      </label>
      <label>
        Prioritet
        <select name="priority" defaultValue="MEDIUM">
          {Object.entries(priorities).map(([value, label]) => (
            <option value={value} key={value}>
              {label}
            </option>
          ))}
        </select>
      </label>
      <button className="primary" disabled={busy}>
        Dodaj zadatak
        <Plus size={16} />
      </button>
    </form>
  );
}
export function InviteForm({ tableId, report, handleError, close }) {
  const [directory, setDirectory] = useState([]),
    [mode, setMode] = useState("email"),
    [busy, setBusy] = useState(false);
  useEffect(() => {
    api("/directory").then(setDirectory).catch(handleError);
  }, [handleError]);
  return (
    <>
      <p className="muted">
        Poziv će se pojaviti na početnom ekranu pozvane osobe.
      </p>
      <div className="tabs invite-tabs">
        <button
          className={mode === "email" ? "active" : ""}
          onClick={() => setMode("email")}
        >
          Mejl adresa
        </button>
        <button
          className={mode === "directory" ? "active" : ""}
          onClick={() => setMode("directory")}
        >
          Imenik
        </button>
      </div>
      <form
        onSubmit={async (e) => {
          e.preventDefault();
          const data = Object.fromEntries(new FormData(e.currentTarget));
          setBusy(true);
          try {
            await api("/tables/" + tableId + "/invitations", {
              method: "POST",
              body:
                mode === "email"
                  ? { email: data.email }
                  : { userId: Number(data.userId) },
            });
            report("Poziv je poslat.");
            close();
          } catch (e) {
            handleError(e);
          } finally {
            setBusy(false);
          }
        }}
      >
        {mode === "email" ? (
          <label>
            Cela mejl adresa
            <input
              name="email"
              type="email"
              placeholder="ime@primer.rs"
              required
              maxLength={254}
            />
          </label>
        ) : (
          <label>
            Osoba iz imenika
            <select name="userId" required defaultValue="">
              <option value="" disabled>
                Izaberite osobu
              </option>
              {directory.map((u) => (
                <option key={u.id} value={u.id}>
                  {u.name} · {u.email}
                </option>
              ))}
            </select>
            <small>Prikazani su samo nalozi sa uključenom vidljivošću.</small>
          </label>
        )}
        <button className="primary" disabled={busy}>
          Pošalji poziv
          <ArrowRight size={16} />
        </button>
      </form>
    </>
  );
}

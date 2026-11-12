import React, { useCallback, useEffect, useState } from "react";
import {
  Bell,
  ChevronRight,
  Columns3,
  LayoutDashboard,
  LogOut,
  Plus,
  Settings2,
  X,
} from "lucide-react";
import { api } from "./api";
import { Avatar, Brand, Invitations, Modal } from "./components";
import Login from "./Login";
import Home from "./Home";
import Board from "./Board";
export default function App() {
  const [user, setUser] = useState(null),
    [loading, setLoading] = useState(true),
    [notice, setNotice] = useState(""),
    [tables, setTables] = useState([]),
    [invitations, setInvitations] = useState([]),
    [selected, setSelected] = useState(null),
    [modal, setModal] = useState(null);
  const report = useCallback((message) => setNotice(message), []);
  const handleError = useCallback(
    (err) => {
      report(err.message);
      if (err.status === 401) {
        sessionStorage.removeItem("tabllo-token");
        setUser(null);
        setSelected(null);
      }
    },
    [report],
  );
  const refresh = useCallback(async () => {
    try {
      const [t, i] = await Promise.all([api("/tables"), api("/invitations")]);
      setTables(t);
      setInvitations(i);
    } catch (e) {
      handleError(e);
    }
  }, [handleError]);
  useEffect(() => {
    if (!sessionStorage.getItem("tabllo-token")) {
      setLoading(false);
      return;
    }
    api("/auth/me")
      .then(setUser)
      .catch(handleError)
      .finally(() => setLoading(false));
  }, [handleError]);
  useEffect(() => {
    if (!user) return;
    refresh();
    window.addEventListener("focus", refresh);
    return () => window.removeEventListener("focus", refresh);
  }, [user?.id, refresh]);
  function login(result) {
    sessionStorage.setItem("tabllo-token", result.token);
    setUser(result.user);
    setNotice("");
  }
  async function logout() {
    try {
      await api("/auth/logout", { method: "POST" });
    } catch (e) {
      report(e.message);
    } finally {
      sessionStorage.removeItem("tabllo-token");
      setUser(null);
      setSelected(null);
    }
  }
  async function createTable(e) {
    e.preventDefault();
    try {
      const t = await api("/tables", {
        method: "POST",
        body: Object.fromEntries(new FormData(e.currentTarget)),
      });
      await refresh();
      setSelected(t.id);
      setModal(null);
    } catch (e) {
      handleError(e);
    }
  }
  async function respond(id, accept) {
    try {
      await api("/invitations/" + id + "/response", {
        method: "POST",
        body: { accept },
      });
      await refresh();
    } catch (e) {
      handleError(e);
    }
  }
  const toast = notice && (
    <div className="toast" role="alert">
      <span>{notice}</span>
      <button
        className="icon-button"
        aria-label="Zatvori obaveštenje"
        onClick={() => setNotice("")}
      >
        <X size={18} />
      </button>
    </div>
  );
  if (loading)
    return (
      <div className="loading">
        <Brand />
        <p>Pripremamo vaš prostor…</p>
      </div>
    );
  if (!user)
    return (
      <>
        <Login onLogin={login} report={report} />
        {toast}
      </>
    );
  return (
    <div className="app-shell">
      <aside className="sidebar">
        <button
          className="brand-button"
          onClick={() => setSelected(null)}
          aria-label="Tabllo početna"
        >
          <Brand />
        </button>
        <div className="workspace-label">
          <span className="workspace-icon">T</span>
          <div>
            <strong>Moj radni prostor</strong>
            <small>Lični prostor za saradnju</small>
          </div>
        </div>
        <nav>
          <button
            className={!selected ? "active" : ""}
            onClick={() => setSelected(null)}
          >
            <LayoutDashboard size={19} />
            Pregled<span className="nav-count">{tables.length}</span>
          </button>
          <button onClick={() => setModal("invitations")}>
            <Bell size={19} />
            Pozivi
            {invitations.length > 0 && (
              <span className="nav-count">{invitations.length}</span>
            )}
          </button>
        </nav>
        <div className="sidebar-section">
          <span>VAŠE TABLE</span>
          <button
            className="icon-button"
            aria-label="Nova tabla"
            onClick={() => setModal("create")}
          >
            <Plus size={17} />
          </button>
        </div>
        <div className="table-nav">
          {tables.map((t, index) => (
            <button
              className={selected === t.id ? "selected" : ""}
              key={t.id}
              onClick={() => setSelected(t.id)}
            >
              <span className={"table-dot tone-" + (index % 3)} />
              <span>{t.name}</span>
            </button>
          ))}
        </div>
        <div className="sidebar-tip">
          <Columns3 size={22} />
          <strong>Korak po korak, zajedno.</strong>
          <p>Mali pomaci prave velike stvari. Zabeležite sledeći.</p>
        </div>
        <footer className="account">
          <Avatar name={user.name} />
          <div>
            <strong>{user.name}</strong>
            <small>{user.email}</small>
          </div>
          <button
            className="icon-button"
            aria-label="Odjavi se"
            onClick={logout}
          >
            <LogOut size={17} />
          </button>
        </footer>
      </aside>
      <main className="main">
        <header className="topbar">
          <span>
            Moj radni prostor
            <ChevronRight size={14} />
            <strong>{selected ? "Tabla" : "Pregled"}</strong>
          </span>
          <div>
            <button
              className="text-button"
              onClick={() => setModal("settings")}
            >
              <Settings2 size={16} />
              Podešavanja
            </button>
            <button
              className="mobile-logout icon-button"
              aria-label="Odjavi se na mobilnom"
              onClick={logout}
            >
              <LogOut size={16} />
            </button>
          </div>
        </header>
        {selected ? (
          <Board
            key={selected}
            id={selected}
            user={user}
            report={report}
            handleError={handleError}
          />
        ) : (
          <Home
            user={user}
            tables={tables}
            invitations={invitations}
            open={setSelected}
            create={() => setModal("create")}
            respond={respond}
          />
        )}
      </main>
      {toast}
      {modal === "create" && (
        <Modal title="Prostor za novu ideju" close={() => setModal(null)}>
          <p className="muted">
            Nova tabla počinje sa listama To Do, In Progress i Done.
          </p>
          <form onSubmit={createTable}>
            <label>
              Naziv table
              <input
                name="name"
                placeholder="Na čemu radimo?"
                maxLength={100}
                required
                autoFocus
              />
            </label>
            <button className="primary">
              Kreiraj tablu
              <Plus size={17} />
            </button>
          </form>
        </Modal>
      )}
      {modal === "invitations" && (
        <Modal title="Pozivi za saradnju" close={() => setModal(null)}>
          <Invitations items={invitations} respond={respond} />
        </Modal>
      )}
      {modal === "settings" && (
        <Modal title="Vaša vidljivost" close={() => setModal(null)}>
          <p className="muted">
            U imeniku ste vidljivi samo kada to uključite. Poziv preko cele mejl
            adrese uvek je moguć.
          </p>
          <label className="checkbox">
            <input
              type="checkbox"
              checked={user.directoryVisible}
              onChange={async (e) => {
                try {
                  setUser(
                    await api("/me/visibility", {
                      method: "PUT",
                      body: { visible: e.target.checked },
                    }),
                  );
                } catch (e) {
                  handleError(e);
                }
              }}
            />
            Prikaži moj nalog u imeniku
          </label>
        </Modal>
      )}
    </div>
  );
}

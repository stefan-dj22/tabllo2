import React, { useState } from "react";
import { ArrowRight, Check, Plus, Search } from "lucide-react";
import { Brand, Invitations } from "./components";
export default function Home({
  user,
  tables,
  invitations,
  open,
  create,
  respond,
}) {
  const [query, setQuery] = useState("");
  return (
    <div className="home-content">
      <div className="page-heading">
        <div>
          <span className="eyebrow">VAŠ TIM, NA ISTOJ STRANI</span>
          <h1>
            Zdravo, {user.name.split(" ")[0]}
            <span className="green-dot">.</span>
          </h1>
          <p className="muted">
            Dobar dan za sledeći korak. Šta danas pokrećemo?
          </p>
        </div>
        <button className="primary" onClick={create}>
          <Plus size={18} />
          Nova tabla
        </button>
      </div>
      <div className="home-banner">
        <div>
          <span className="eyebrow">OD IDEJE DO URAĐENOG</span>
          <h2>
            Sve na svom mestu.
            <br />
            Svi u istom toku.
          </h2>
          <p>Dogovorite zaduženja. Pratite napredak. Radite zajedno.</p>
        </div>
        <div className="banner-flow" aria-hidden="true">
          <span>
            <i />
            To Do
          </span>
          <ArrowRight />
          <span>
            <i />
            In Progress
          </span>
          <ArrowRight />
          <span>
            <Check size={15} />
            Done
          </span>
        </div>
      </div>
      {invitations.length > 0 && (
        <section className="section">
          <div className="section-heading">
            <h2>
              Imate poziv za saradnju{" "}
              <span className="count">{invitations.length}</span>
            </h2>
          </div>
          <Invitations items={invitations} respond={respond} />
        </section>
      )}
      <div className="section-heading">
        <h2>
          Vaše table <span className="count">{tables.length}</span>
        </h2>
        <label className="search">
          <Search size={17} />
          <input
            aria-label="Pretraži table"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Pronađi tablu…"
          />
        </label>
      </div>
      {[
        ["CREATOR", "Table koje ste kreirali"],
        ["MEMBER", "Table kojima ste se pridružili"],
      ].map(([role, label]) => (
        <section className="table-group" key={role}>
          <h3>{label}</h3>
          <div className="table-grid">
            {tables
              .filter(
                (t) =>
                  t.role === role &&
                  t.name.toLowerCase().includes(query.toLowerCase()),
              )
              .map((t, index) => (
                <button
                  key={t.id}
                  className="table-tile"
                  onClick={() => open(t.id)}
                >
                  <div className={"tile-art tone-" + (index % 3)}>
                    <div className="tiny-board">
                      <i />
                      <i />
                      <i />
                    </div>
                    <span className="tile-role">
                      {role === "CREATOR" ? "Creator" : "Member"}
                    </span>
                  </div>
                  <div className="tile-title">
                    <div>
                      <h3>{t.name}</h3>
                      <p>Otvorite prostor za saradnju</p>
                    </div>
                    <ArrowRight size={19} />
                  </div>
                </button>
              ))}
            {role === "CREATOR" && (
              <button className="new-tile" onClick={create}>
                <span>
                  <Plus size={24} />
                </span>
                <strong>Kreirajte novu tablu</strong>
                <small>Dajte sledećoj ideji prostor.</small>
              </button>
            )}
            {role === "MEMBER" && !tables.some((t) => t.role === role) && (
              <p className="muted empty-inline">
                Prihvaćene pozive pronaći ćete ovde.
              </p>
            )}
          </div>
        </section>
      ))}
      <footer className="page-footer">
        <span>Napredak počinje jednim zadatkom.</span>
        <Brand />
      </footer>
    </div>
  );
}

import React, { useState } from "react";
import { ArrowRight, Check, CircleHelp } from "lucide-react";
import { api } from "./api";
import { Brand, Avatar } from "./components";
export default function Login({ onLogin, report }) {
  const [busy, setBusy] = useState(false);
  async function submit(e) {
    e.preventDefault();
    setBusy(true);
    const body = Object.fromEntries(new FormData(e.currentTarget));
    try {
      onLogin(await api("/auth/login", { method: "POST", body, token: null }));
    } catch (err) {
      report(err.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <div className="login-page">
      <section className="login-story">
        <Brand />
        <div>
          <span className="eyebrow">MANJE DOGOVARANJA. VIŠE URAĐENOG.</span>
          <h1>
            Dobre ideje
            <br />
            zaslužuju <em>plan.</em>
          </h1>
          <p>
            Jedno mesto za zadatke, ljude i sledeći korak.
            <br />
            Vaš tim, na istoj strani.
          </p>
          <div className="preview-cards" aria-hidden="true">
            <div>
              <span className="pill high">High</span>
              <h3>Od ideje do realizacije</h3>
              <span className="mini-line" />
              <span className="mini-line short" />
              <footer>
                <Avatar name="Ana Petrović" />
                <span>In Progress →</span>
              </footer>
            </div>
            <div>
              <Check size={24} />
              <h3>Jasan sledeći korak.</h3>
              <p>Za svakoga u timu.</p>
            </div>
          </div>
        </div>
        <small>Prostor za tim. Mesto za napredak.</small>
      </section>
      <section className="login-form">
        <div>
          <span className="eyebrow">DOBRO DOŠLI NA TABLLO</span>
          <h2>Hajde da pokrenemo stvari.</h2>
          <p className="muted">
            Prijavite se i nastavite tamo gde je vaš tim stao.
          </p>
          <form onSubmit={submit}>
            <label>
              Mejl adresa
              <input
                name="email"
                type="email"
                placeholder="ime@tabllo.test"
                autoComplete="username"
                required
              />
            </label>
            <label>
              Lozinka
              <input
                name="password"
                type="password"
                placeholder="Unesite lozinku"
                autoComplete="current-password"
                required
              />
            </label>
            <button className="primary" disabled={busy}>
              {busy ? "Prijavljivanje…" : "Prijavi se"}
              <ArrowRight size={17} />
            </button>
          </form>
          <div className="demo-note">
            <CircleHelp size={18} />
            <div>
              <strong>Istražujete demo?</strong>
              <p>
                Ana: ana@tabllo.test · Marko: marko@tabllo.test
                <br />
                Lozinka: <code>Tabllo123!</code>
              </p>
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}

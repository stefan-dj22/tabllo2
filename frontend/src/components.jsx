import React, { useEffect, useRef } from "react";
import { X } from "lucide-react";
export const phases = {
  TODO: "To Do",
  IN_PROGRESS: "In Progress",
  DONE: "Done",
};
export const priorities = { LOW: "Low", MEDIUM: "Medium", HIGH: "High" };
export function Avatar({ name, small = false }) {
  return (
    <span className={"avatar " + (small ? "small" : "")} title={name}>
      {name
        .split(" ")
        .slice(0, 2)
        .map((s) => s[0])
        .join("")}
    </span>
  );
}
export function Brand() {
  return (
    <span className="brand">
      <span className="brand-symbol">
        <i />
        <i />
        <i />
      </span>
      tabllo<span className="brand-dot">.</span>
    </span>
  );
}
export function Modal({ title, children, close }) {
  const ref = useRef(null);
  useEffect(() => {
    const d = ref.current;
    d.showModal();
    return () => d.close();
  }, []);
  return (
    <dialog
      ref={ref}
      onCancel={(e) => {
        e.preventDefault();
        close();
      }}
      onClick={(e) => {
        if (e.target === ref.current) close();
      }}
    >
      <div className="modal-heading">
        <h2>{title}</h2>
        <button className="icon-button" aria-label="Zatvori" onClick={close}>
          <X size={20} />
        </button>
      </div>
      {children}
    </dialog>
  );
}
export function Invitations({ items, respond }) {
  return items.length ? (
    <div className="invitations">
      {items.map((i) => (
        <div className="invitation" key={i.id}>
          <div>
            <strong>{i.tableName}</strong>
            <p>{i.senderName} vas poziva na saradnju.</p>
          </div>
          <button className="secondary" onClick={() => respond(i.id, false)}>
            Odbij
          </button>
          <button className="primary" onClick={() => respond(i.id, true)}>
            Prihvati
          </button>
        </div>
      ))}
    </div>
  ) : (
    <p className="muted">Trenutno nema novih poziva.</p>
  );
}

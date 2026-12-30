import React, { useEffect, useState } from 'react';

const API = import.meta.env.VITE_API_URL || 'http://localhost:8080';
const ROLES = [
  { id: 'MEDECIN', label: 'Médecin', email: 'medecin@ordolink.tn', password: 'medecin' },
  { id: 'PHARMACIEN', label: 'Pharmacien', email: 'pharmacien@ordolink.tn', password: 'pharmacien' },
  { id: 'PATIENT', label: 'Patient', email: 'patient@ordolink.tn', password: 'patient' },
];

async function request(path, token, options = {}) {
  const response = await fetch(`${API}${path}`, {
    ...options,
    headers: {
      ...(options.body ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...options.headers,
    },
  });
  const body = await response.json().catch(() => null);
  if (!response.ok) throw new Error(body?.message || body?.error || `Erreur ${response.status}`);
  return body;
}

export default function App() {
  const [session, setSession] = useState(() => JSON.parse(localStorage.getItem('ordolink-session') || 'null'));
  const [roleId, setRoleId] = useState(() => session?.role || 'MEDECIN');
  const [email, setEmail] = useState(() => ROLES.find((role) => role.id === (session?.role || 'MEDECIN'))?.email || '');
  const [password, setPassword] = useState(() => ROLES.find((role) => role.id === (session?.role || 'MEDECIN'))?.password || '');
  const [notice, setNotice] = useState(null);
  const [busy, setBusy] = useState(false);
  const role = ROLES.find((item) => item.id === roleId) || ROLES[0];

  useEffect(() => {
    if (!session || session.role === roleId) return;
    setSession(null);
    localStorage.removeItem('ordolink-session');
  }, [roleId]);

  async function signIn(event) {
    event.preventDefault();
    setBusy(true);
    setNotice(null);
    try {
      const result = await request('/api/v1/auth/login', null, {
        method: 'POST', body: JSON.stringify({ email, password }),
      });
      if (result.role !== roleId) throw new Error(`Ce compte appartient à l’espace ${result.role}.`);
      const nextSession = { token: result.accessToken, userId: result.userId, role: result.role };
      setSession(nextSession);
      localStorage.setItem('ordolink-session', JSON.stringify(nextSession));
      setNotice({ type: 'success', text: 'Connexion réussie.' });
    } catch (error) {
      setNotice({ type: 'error', text: error.message });
    } finally {
      setBusy(false);
    }
  }

  function signOut() {
    setSession(null);
    localStorage.removeItem('ordolink-session');
    setNotice(null);
  }

  function chooseRole(nextRole) {
    setRoleId(nextRole.id);
    setEmail(nextRole.email);
    setPassword(nextRole.password);
    setNotice(null);
  }

  return (
    <div className="site-shell">
      <header className="site-header">
        <a className="brand" href="#accueil" aria-label="OrdoLink, accueil">
          <span className="brand-mark">O</span>
          <span className="brand-name">OrdoLink</span>
        </a>
        <nav className="role-nav" aria-label="Choisir un espace">
          {ROLES.map((item) => (
            <button key={item.id} className={item.id === roleId ? 'role-link active' : 'role-link'} onClick={() => chooseRole(item)}>
              {item.label}
            </button>
          ))}
        </nav>
        <div className="header-account">
          {session ? <><span className="signed-in">{role.label}</span><button className="button button-plain" onClick={signOut}>Déconnexion</button></> : <span className="account-label">Portail de soins</span>}
        </div>
      </header>

      <main className="main-content">
        <div className="page-heading">
          <div>
            <p className="kicker">ESPACE {role.label.toUpperCase()}</p>
            <h1>{session ? roleHeading(roleId) : 'Connexion'}</h1>
            <p className="page-description">{session ? roleDescription(roleId) : `Connectez-vous pour accéder à votre espace ${role.label.toLowerCase()}.`}</p>
          </div>
          {session && <span className="connection-state"><i /> Connecté</span>}
        </div>

        {!session ? (
          <form className="panel login-panel" onSubmit={signIn}>
            <div className="panel-heading"><div><h2>Se connecter</h2><p>Utilisez votre compte OrdoLink.</p></div></div>
            <div className="field-grid">
              <label className="field">Adresse email<input type="email" autoComplete="username" value={email} onChange={(event) => setEmail(event.target.value)} required /></label>
              <label className="field">Mot de passe<input type="password" autoComplete="current-password" value={password} onChange={(event) => setPassword(event.target.value)} required /></label>
            </div>
            <div className="panel-actions"><button className="button button-primary" disabled={busy}>{busy ? 'Connexion…' : 'Se connecter'}</button><button className="button button-plain" type="button" onClick={() => { setEmail(role.email); setPassword(role.password); }}>Remplir le compte démo</button></div>
          </form>
        ) : (
          <RoleWorkspace roleId={roleId} session={session} notify={setNotice} />
        )}

        {notice && <div className={`notice ${notice.type}`} role="status">{notice.text}</div>}
      </main>

      <footer className="site-footer"><span>OrdoLink</span><span>Ordonnances et délivrances</span></footer>
    </div>
  );
}

function roleHeading(roleId) {
  return { MEDECIN: 'Nouvelle ordonnance', PHARMACIEN: 'Délivrance', PATIENT: 'Mes ordonnances' }[roleId];
}

function roleDescription(roleId) {
  return {
    MEDECIN: 'Recherchez un patient, choisissez un médicament et créez son ordonnance.',
    PHARMACIEN: 'Recherchez une ordonnance, vérifiez le stock et enregistrez la délivrance.',
    PATIENT: 'Consultez vos ordonnances et le statut de leur délivrance.',
  }[roleId];
}

function RoleWorkspace({ roleId, session, notify }) {
  if (roleId === 'MEDECIN') return <DoctorWorkspace session={session} notify={notify} />;
  if (roleId === 'PHARMACIEN') return <PharmacistWorkspace session={session} notify={notify} />;
  return <PatientWorkspace session={session} notify={notify} />;
}

function DoctorWorkspace({ session, notify }) {
  const [patientEmail, setPatientEmail] = useState('');
  const [patient, setPatient] = useState(null);
  const [patientMatches, setPatientMatches] = useState([]);
  const [search, setSearch] = useState('');
  const [medicines, setMedicines] = useState([]);
  const [medicine, setMedicine] = useState(null);
  const [quantity, setQuantity] = useState('1');
  const [created, setCreated] = useState(null);

  useEffect(() => {
    if (patientEmail.trim().length < 2 || patient) { setPatientMatches([]); return undefined; }
    const timer = setTimeout(() => request(`/api/v1/patients/search?q=${encodeURIComponent(patientEmail)}`, session.token)
      .then((matches) => setPatientMatches(matches || []))
      .catch((error) => notify({ type: 'error', text: error.message })), 250);
    return () => clearTimeout(timer);
  }, [patientEmail, patient, session.token, notify]);

  useEffect(() => {
    if (search.trim().length < 2) { setMedicines([]); return undefined; }
    const timer = setTimeout(() => request(`/api/v1/medicaments?q=${encodeURIComponent(search)}&size=8`, session.token)
      .then((page) => setMedicines(page.content || []))
      .catch((error) => notify({ type: 'error', text: error.message })), 250);
    return () => clearTimeout(timer);
  }, [search, session.token, notify]);

  async function createPrescription(event) {
    event.preventDefault();
    notify(null);
    try {
      const result = await request('/api/v1/ordonnances', session.token, {
        method: 'POST',
        body: JSON.stringify({
          patientId: patient.id,
          dateExpiration: new Date(Date.now() + 30 * 86400000).toISOString().slice(0, 10),
          lignes: [{ medicamentId: medicine.id, quantite: Number(quantity) }],
        }),
      });
      setCreated(result);
      notify({ type: 'success', text: 'Ordonnance créée.' });
    } catch (error) { notify({ type: 'error', text: error.message }); }
  }

  return <section className="panel workflow-panel">
    <div className="panel-heading"><div><p className="step-label">1 · PATIENT</p><h2>À qui est destinée l’ordonnance&nbsp;?</h2></div></div>
    <div className="lookup-form">
      <label className="field">Email du patient<input type="email" value={patientEmail} onChange={(event) => { setPatientEmail(event.target.value); setPatient(null); setCreated(null); }} placeholder="Tapez l’adresse email du patient" required /></label>
    </div>
    {patientEmail.trim().length >= 2 && !patient && <div className="search-results" role="listbox" aria-label="Patients correspondants">
      {patientMatches.length ? patientMatches.map((match) => <button type="button" className="search-result" key={match.id} onClick={() => { setPatient(match); setPatientMatches([]); notify({ type: 'success', text: `Patient sélectionné : ${match.nom}.` }); }}><span className="result-avatar">{match.nom?.slice(0, 1).toUpperCase()}</span><span className="result-copy"><strong>{match.nom}</strong><small>{match.email}</small></span><span className="result-hint">Sélectionner</span></button>) : <p className="search-empty">Aucun patient trouvé.</p>}
    </div>}
    {patient && <div className="patient-confirmation"><span className="initial-avatar">{patient.nom?.slice(0, 1).toUpperCase()}</span><div><strong>{patient.nom}</strong><small>{patient.email}</small></div><span className="verified-tag">Patient vérifié</span></div>}

    <div className="section-divider" />
    <form onSubmit={createPrescription}>
      <div className="panel-heading compact-heading"><div><p className="step-label">2 · TRAITEMENT</p><h2>Ajouter un médicament</h2></div></div>
      <label className="field">Rechercher par nom<input value={search} onChange={(event) => { setSearch(event.target.value); setMedicine(null); }} placeholder="Ex. Paracetamol" /></label>
      {medicines.length > 0 && <div className="medicine-results">{medicines.map((item) => <button type="button" key={item.id} className={medicine?.id === item.id ? 'medicine-choice chosen' : 'medicine-choice'} onClick={() => setMedicine(item)}><span><strong>{item.nom}</strong><small>{item.categorie}</small></span><span className="medicine-price">{item.prix} TND</span></button>)}</div>}
      {medicine && <div className="selected-medicine"><span>Choisi</span><strong>{medicine.nom}</strong><span>{medicine.prix} TND</span></div>}
      <div className="bottom-form-row"><label className="field quantity-field">Quantité<input type="number" min="1" value={quantity} onChange={(event) => setQuantity(event.target.value)} required /></label><button className="button button-primary" disabled={!patient || !medicine}>Créer l’ordonnance</button></div>
    </form>
    {created && <RecordResult title="Ordonnance créée" id={created.id} status={created.statut} />}
  </section>;
}

function PharmacistWorkspace({ session, notify }) {
  const [ordonnanceId, setOrdonnanceId] = useState('');
  const [ordonnanceMatches, setOrdonnanceMatches] = useState([]);
  const [pharmacyId, setPharmacyId] = useState('PHARMACIE-DEMO-001');
  const [ordonnance, setOrdonnance] = useState(null);
  const [delivery, setDelivery] = useState(null);
  const [inventoryReady, setInventoryReady] = useState(false);

  useEffect(() => {
    if (ordonnanceId.trim().length < 1) { setOrdonnanceMatches([]); return undefined; }
    const timer = setTimeout(() => request(`/api/v1/ordonnances/search?q=${encodeURIComponent(ordonnanceId)}`, session.token)
      .then((matches) => setOrdonnanceMatches(matches || []))
      .catch((error) => notify({ type: 'error', text: error.message })), 250);
    return () => clearTimeout(timer);
  }, [ordonnanceId, session.token, notify]);

  async function loadPrescription(id) {
    if (!id) return;
    notify(null); setOrdonnance(null); setDelivery(null); setInventoryReady(false);
    try {
      setOrdonnanceId(id);
      setOrdonnanceMatches([]);
      const order = await request(`/api/v1/ordonnances/${id}`, session.token);
      const existing = await request(`/api/v1/delivrances?ordonnanceId=${id}`, session.token).catch(() => null);
      if (existing) {
        setDelivery(existing);
        notify({ type: 'info', text: `Une délivrance existe déjà : ${existing.statut}. Créez une nouvelle ordonnance pour recommencer.` });
        return;
      }
      setOrdonnance(order);
      const stockChecks = await Promise.all(order.lignes.map((line) => request(`/api/v1/stock/inventory/${encodeURIComponent(pharmacyId)}/${line.medicamentId}`, session.token).catch(() => null)));
      const ready = stockChecks.every(Boolean);
      setInventoryReady(ready);
      notify({ type: ready ? 'success' : 'info', text: ready ? 'Ordonnance chargée. Stock disponible.' : 'Ordonnance chargée. Préparez le stock avant de délivrer.' });
    } catch (error) { notify({ type: 'error', text: error.message }); }
  }

  async function prepareStock() {
    notify(null);
    try {
      for (const line of ordonnance.lignes) {
        try { await request(`/api/v1/stock/inventory/${encodeURIComponent(pharmacyId)}/${line.medicamentId}`, session.token); }
        catch {
          await request('/api/v1/stock/inventory', session.token, {
            method: 'POST', body: JSON.stringify({ pharmacyId, medicationId: line.medicamentId, quantity: 100 }),
          });
        }
      }
      setInventoryReady(true);
      notify({ type: 'success', text: 'Stock de démonstration prêt.' });
    } catch (error) { notify({ type: 'error', text: error.message }); }
  }

  async function deliver() {
    notify(null);
    try {
      const result = await request('/api/v1/delivrances', session.token, {
        method: 'POST', body: JSON.stringify({ ordonnanceId, pharmacieId: pharmacyId }),
      });
      setDelivery(result);
      notify({ type: result.statut === 'CONFIRMEE' ? 'success' : 'info', text: `Délivrance : ${result.statut}.` });
    } catch (error) { notify({ type: 'error', text: error.message }); }
  }

  return <section className="panel workflow-panel">
    <div className="panel-heading"><div><p className="step-label">RECHERCHE</p><h2>Ouvrir une ordonnance</h2><p>Entrez l’identifiant fourni par le médecin.</p></div></div>
    <div className="lookup-form pharmacist-form">
      <label className="field">Identifiant de l’ordonnance<input value={ordonnanceId} onChange={(event) => { setOrdonnanceId(event.target.value); setOrdonnance(null); setDelivery(null); setInventoryReady(false); notify(null); }} placeholder="Tapez le début de l’identifiant" /></label>
      <label className="field">Pharmacie<input value={pharmacyId} onChange={(event) => { setPharmacyId(event.target.value); setInventoryReady(false); }} required /></label>
    </div>
    {ordonnanceId.trim().length >= 1 && !ordonnance && <div className="search-results order-search-results" role="listbox" aria-label="Ordonnances correspondantes">
      {ordonnanceMatches.length ? ordonnanceMatches.map((match) => <button type="button" className="search-result" key={match.id} onClick={() => loadPrescription(match.id)}><span className="result-avatar order-avatar">Rx</span><span className="result-copy"><strong>{match.id}</strong><small>Patient : {match.patientId}</small></span><Status value={match.statut} /></button>) : <p className="search-empty">Aucune ordonnance correspondante.</p>}
    </div>}
    {ordonnance && <div className="order-summary"><div><span>Patient</span><strong>{ordonnance.patientId}</strong></div><div><span>Date d’expiration</span><strong>{ordonnance.dateExpiration}</strong></div><div><span>État</span><Status value={ordonnance.statut} /></div></div>}
    {ordonnance && <div className="delivery-actions">{!inventoryReady && <button className="button button-secondary" type="button" onClick={prepareStock}>Préparer le stock démo</button>}<button className="button button-primary" type="button" disabled={!inventoryReady || ordonnance.statut !== 'ACTIVE'} onClick={deliver}>Confirmer la délivrance</button></div>}
    {delivery && <RecordResult title="Délivrance" id={delivery.id} status={delivery.statut} detail={delivery.motifEchec} />}
  </section>;
}

function PatientWorkspace({ session, notify }) {
  const [orders, setOrders] = useState([]);
  const [deliveries, setDeliveries] = useState({});
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    setLoading(true);
    request(`/api/v1/ordonnances?patientId=${session.userId}`, session.token)
      .then(async (result) => {
        if (!active) return;
        setOrders(result);
        const found = await request(`/api/v1/delivrances?patientId=${session.userId}`, session.token).catch(() => []);
        if (active) setDeliveries(Object.fromEntries(found.map((delivery) => [delivery.ordonnanceId, delivery])));
      })
      .catch((error) => notify({ type: 'error', text: error.message }))
      .finally(() => { if (active) setLoading(false); });
    return () => { active = false; };
  }, [session.token, session.userId]);

  return <section className="panel records-panel">
    <div className="panel-heading"><div><h2>Historique</h2><p>{orders.length} ordonnance{orders.length === 1 ? '' : 's'}</p></div></div>
    {loading ? <p className="empty-message">Chargement…</p> : orders.length === 0 ? <p className="empty-message">Aucune ordonnance pour le moment.</p> : <div className="records-list">{orders.map((order) => {
      const delivery = deliveries[order.id];
      return <article className="record-row" key={order.id}><div className="record-main"><strong>Ordonnance</strong><code>{order.id}</code><small>Expire le {order.dateExpiration}</small></div><div className="record-cell"><span>Ordonnance</span><Status value={order.statut} /></div><div className="record-cell"><span>Délivrance</span>{delivery ? <Status value={delivery.statut} /> : <strong className="muted-value">Pas encore délivrée</strong>}</div>{delivery?.montantTotal != null && <div className="record-cell"><span>Montant total</span><strong>{delivery.montantTotal} TND</strong></div>}</article>;
    })}</div>}
  </section>;
}

function Status({ value }) {
  const labels = { ACTIVE: 'Active', DELIVREE: 'Délivrée', CONFIRMEE: 'Confirmée', ANNULEE: 'Annulée', EN_ATTENTE: 'En attente', A_TRAITER_MANUELLEMENT: 'À traiter', EXPIREE: 'Expirée' };
  return <span className={`status status-${String(value || '').toLowerCase()}`}>{labels[value] || value}</span>;
}

function RecordResult({ title, id, status, detail }) {
  return <div className="result-panel"><div className="result-heading"><strong>{title}</strong><Status value={status} /></div>{id && <code>{id}</code>}{detail && <p>{detail}</p>}</div>;
}

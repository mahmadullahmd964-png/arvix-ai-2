import { useEffect, useState } from 'react';
import { onAuthStateChanged, signInWithEmailAndPassword, signOut, User } from 'firebase/auth';
import { collection, doc, onSnapshot, updateDoc, deleteDoc } from 'firebase/firestore';
import { auth, db } from './firebase';

type Cust = { id: string; email: string; displayName?: string; status: 'active' | 'suspended'; role: string; createdAt?: number };

function Login({ error }: { error: string }) {
  const [email, setEmail] = useState(''); const [pass, setPass] = useState(''); const [err, setErr] = useState(error);
  return (
    <div className="min-h-screen flex items-center justify-center">
      <form className="bg-slate-900 p-8 rounded-2xl w-96 space-y-4 border border-cyan-500/30" onSubmit={async (e) => { e.preventDefault(); try { await signInWithEmailAndPassword(auth, email, pass); } catch (x: any) { setErr(x.message); } }}>
        <h1 className="text-2xl font-bold text-cyan-400">ARVIX Admin</h1>
        <input className="w-full p-2 rounded bg-slate-800" placeholder="Admin email" value={email} onChange={(e) => setEmail(e.target.value)} />
        <input className="w-full p-2 rounded bg-slate-800" type="password" placeholder="Password" value={pass} onChange={(e) => setPass(e.target.value)} />
        {err && <p className="text-red-400 text-sm">{err}</p>}
        <button className="w-full p-2 rounded bg-cyan-600 font-semibold">Sign in</button>
      </form>
    </div>
  );
}

function Dashboard() {
  const [rows, setRows] = useState<Cust[]>([]); const [q, setQ] = useState('');
  useEffect(() => onSnapshot(collection(db, 'users'), (s) => setRows(s.docs.map((d) => ({ id: d.id, ...(d.data() as any) })))), []);
  const day = Date.now() - 864e5;
  const stat = (l: string, v: number) => <div className="bg-slate-900 rounded-xl p-5 border border-cyan-500/20"><div className="text-slate-400 text-sm">{l}</div><div className="text-3xl font-bold">{v}</div></div>;
  const list = rows.filter((r) => (r.email + (r.displayName ?? '')).toLowerCase().includes(q.toLowerCase()));
  return (
    <div className="p-6 max-w-5xl mx-auto space-y-6">
      <div className="flex justify-between items-center"><h1 className="text-2xl font-bold text-cyan-400">ARVIX Admin Dashboard</h1><button className="px-3 py-1 rounded bg-slate-800" onClick={() => signOut(auth)}>Log out</button></div>
      <div className="grid grid-cols-2 md:grid-cols-4 gap-4">
        {stat('Total customers', rows.length)}{stat('Active', rows.filter((r) => r.status === 'active').length)}
        {stat('Suspended', rows.filter((r) => r.status === 'suspended').length)}{stat('New in 24h', rows.filter((r) => (r.createdAt ?? 0) > day).length)}
      </div>
      <p className="text-xs text-slate-500">Usage and AI request statistics will appear here once the AI backend logs requests.</p>
      <input className="w-full p-2 rounded bg-slate-800" placeholder="Search customers" value={q} onChange={(e) => setQ(e.target.value)} />
      <table className="w-full text-left text-sm"><thead className="text-slate-400"><tr><th className="py-2">Email</th><th>Name</th><th>Status</th><th>Actions</th></tr></thead><tbody>
        {list.map((r) => (
          <tr key={r.id} className="border-t border-slate-800"><td className="py-2">{r.email}</td><td>{r.displayName}</td>
            <td className={r.status === 'active' ? 'text-green-400' : 'text-red-400'}>{r.status}</td>
            <td className="space-x-2">
              <button className="px-2 py-1 rounded bg-slate-800" onClick={() => updateDoc(doc(db, 'users', r.id), { status: r.status === 'active' ? 'suspended' : 'active' })}>{r.status === 'active' ? 'Suspend' : 'Activate'}</button>
              <button className="px-2 py-1 rounded bg-red-900" onClick={() => confirm('Delete profile ' + r.email + '? (login stays until removed in Firebase console)') && deleteDoc(doc(db, 'users', r.id))}>Delete</button>
            </td></tr>
        ))}</tbody></table>
    </div>
  );
}

export default function App() {
  const [user, setUser] = useState<User | null>(null); const [isAdmin, setAdmin] = useState(false); const [ready, setReady] = useState(false); const [err, setErr] = useState('');
  useEffect(() => onAuthStateChanged(auth, async (u) => {
    if (u) { const t = await u.getIdTokenResult(true); if (t.claims.admin === true) setAdmin(true); else { setErr('This account is not an admin.'); await signOut(auth); u = null; } } else setAdmin(false);
    setUser(u); setReady(true);
  }), []);
  if (!ready) return null;
  return user && isAdmin ? <Dashboard /> : <Login error={err} />;
}

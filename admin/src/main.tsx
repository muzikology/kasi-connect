import { StrictMode, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { setTokens } from './api';
import Listings from './Listings';
import Login from './Login';
import { Agents, Reports } from './Moderation';
import './styles.css';

const tabs = { listings: 'Listings', reports: 'Reports', agents: 'Agents' };

function App() {
  const [signedIn, setSignedIn] = useState(false);
  const [tab, setTab] = useState<keyof typeof tabs>('listings');

  if (!signedIn) return <Login onSignedIn={() => setSignedIn(true)} />;

  return (
    <main>
      <header>
        <strong>KasiConnect admin</strong>
        <nav>
          {(Object.keys(tabs) as (keyof typeof tabs)[]).map((key) => (
            <button key={key} className={key === tab ? 'selected' : ''} onClick={() => setTab(key)}>
              {tabs[key]}
            </button>
          ))}
          <button
            onClick={() => {
              setTokens(null);
              setSignedIn(false);
            }}
          >
            Sign out
          </button>
        </nav>
      </header>
      {tab === 'listings' && <Listings />}
      {tab === 'reports' && <Reports />}
      {tab === 'agents' && <Agents />}
    </main>
  );
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);

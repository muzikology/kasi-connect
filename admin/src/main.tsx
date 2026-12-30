import { StrictMode, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { setTokens } from './api';
import Audit from './Audit';
import Listings from './Listings';
import Login from './Login';
import { Agents, Reports } from './Moderation';
import Recommendations from './Recommendations';
import Reviews from './Reviews';
import './styles.css';

const tabs = {
  listings: 'Listings',
  reports: 'Reports',
  reviews: 'Reviews',
  agents: 'Agents',
  recommendations: 'Recommendations',
  audit: 'Audit',
};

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
      {tab === 'reviews' && <Reviews />}
      {tab === 'agents' && <Agents />}
      {tab === 'recommendations' && <Recommendations />}
      {tab === 'audit' && <Audit />}
    </main>
  );
}

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);

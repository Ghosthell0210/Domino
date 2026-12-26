import {createRoot} from 'react-dom/client';
import App from './App.tsx';
import './index.css';

declare global {
  interface Window {
    __DOMINO_BOOTED__?: boolean;
  }
}

if (!window.__DOMINO_BOOTED__) {
  window.__DOMINO_BOOTED__ = true;
  const rootEl = document.getElementById('root');
  if (rootEl) {
    createRoot(rootEl).render(<App />);
  }
}

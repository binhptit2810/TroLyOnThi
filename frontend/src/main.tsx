import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { ToastProvider } from './shared/components/ToastProvider';
import App from './App';
import './styles/global.css';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ToastProvider>
      <App />
    </ToastProvider>
  </StrictMode>,
);

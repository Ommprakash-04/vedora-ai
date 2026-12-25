import { describe, it, expect } from 'vitest';
import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { LandingPage } from '../pages/public/LandingPage';
import { AuthProvider } from '../context/AuthContext';
import { ToastProvider } from '../context/ToastContext';

describe('LandingPage', () => {
  it('renders VIDORA AI brand, tagline, and primary studio CTAs', () => {
    render(
      <MemoryRouter>
        <ToastProvider>
          <AuthProvider>
            <LandingPage />
          </AuthProvider>
        </ToastProvider>
      </MemoryRouter>
    );

    expect(screen.getAllByText(/Create\. Imagine\. Animate\./i).length).toBeGreaterThan(0);
    expect(screen.getByRole('link', { name: /Text-to-Video Studio/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /Animate an Image/i })).toBeInTheDocument();
    expect(screen.getByText(/Transparent Free Tier/i)).toBeInTheDocument();
  });
});

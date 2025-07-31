'use client'
import React, { useState } from 'react';

export default function Footer() {
  const [showLinks, setShowLinks] = useState(false);

  return (
    <footer style={{ background: '#181818', color: '#fff', padding: '2rem 0', textAlign: 'center' }}>
      <p>© 2025 MarketWave. All rights reserved.</p>
      <button
        style={{
          margin: '1rem 0',
          padding: '0.5rem 1rem',
          background: '#0070f3',
          color: '#fff',
          border: 'none',
          borderRadius: '4px',
          cursor: 'pointer'
        }}
        onClick={() => setShowLinks((prev) => !prev)}
        aria-expanded={showLinks}
      >
        {showLinks ? 'Hide Links' : 'Show Quick Links'}
      </button>
      {showLinks && (
        <div style={{ marginTop: '1rem' }}>
          <a href="/about" style={{ color: '#fff', margin: '0 1rem' }}>About Us</a>
          <a href="/contact" style={{ color: '#fff', margin: '0 1rem' }}>Contact</a>
          <a href="/privacy" style={{ color: '#fff', margin: '0 1rem' }}>Privacy Policy</a>
        </div>
      )}
      <div style={{ marginTop: '1rem' }}>
        <span>Follow us: </span>
        <a href="https://twitter.com/" target="_blank" rel="noopener noreferrer" style={{ color: '#1da1f2', margin: '0 0.5rem' }}>Twitter</a>
        <a href="https://facebook.com/" target="_blank" rel="noopener noreferrer" style={{ color: '#4267B2', margin: '0 0.5rem' }}>Facebook</a>
        <a href="https://instagram.com/" target="_blank" rel="noopener noreferrer" style={{ color: '#C13584', margin: '0 0.5rem' }}>Instagram</a>
      </div>
    </footer>
  );
}

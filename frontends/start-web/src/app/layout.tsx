import '@fontsource-variable/space-grotesk';
import '@fontsource/ibm-plex-mono/400.css';
import './globals.css';
import type { ReactNode } from 'react';

export const metadata = {
  title: 'Pyahu Initializer',
  description: 'Generate a Spring Boot service that already follows the Pyahu Initializer guides.',
};

export default function RootLayout({ children }: { children: ReactNode }) {
  return (
    <html lang="en">
      <body>
        <header className="site-header">
          {/* The Pyahu mark goes to pyahu.io, the product's name to this page, as on every Pyahu Community site. */}
          <span className="brand">
            <a href="https://pyahu.io" tabIndex={-1} aria-hidden="true">
              <img src="/mark.svg" alt="" width="30" height="30" />
            </a>
            <span>
              <a href="https://pyahu.io" aria-label="Pyahu Community">
                pyahu
              </a>
              <span className="brand-divider">/</span>
              <a className="brand-product" href="/" aria-label="Pyahu Initializer start">
                start
              </a>
            </span>
          </span>
          <span className="badge" title="Usable and still changing; every combination is built and started by CI">
            Public preview
          </span>
          <nav aria-label="Primary navigation">
            <a href="https://initializer.pyahu.io/guides/">Guides</a>
            <a href="https://github.com/pyahu/initializer">GitHub</a>
          </nav>
        </header>
        {children}
      </body>
    </html>
  );
}

/**
 * Shared product footer. Every page uses the same wording so the interface
 * never shows development-phase text.
 */
export default function AppFooter() {
  return (
    <footer className="footer">
      <span>AMTVM · Certificate Verification Platform</span>
      <span className="muted">
        Demonstration environment — institution data is simulated.
      </span>
    </footer>
  );
}

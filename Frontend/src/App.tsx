import { BrowserRouter, Link, NavLink, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import DashboardPage from './pages/DashboardPage'
import ExceptionReviewPage from './pages/ExceptionReviewPage'
import ImportPage from './pages/ImportPage'
import ReportsPage from './pages/ReportsPage'
import ResultsPage from './pages/ResultsPage'
import RunHistoryPage from './pages/RunHistoryPage'
import './App.css'

const navigation = [
  { label: 'Dashboard', path: '/', icon: 'dashboard' },
  { label: 'Import feeds', path: '/import', icon: 'import' },
  { label: 'Reconciliation', path: '/reconciliation', icon: 'reconciliation' },
  { label: 'Exceptions', path: '/exceptions', icon: 'exceptions' },
  { label: 'Reports', path: '/reports', icon: 'reports' },
  { label: 'Run history', path: '/history', icon: 'history' },
] as const

type IconName = (typeof navigation)[number]['icon']

const pages = [
  {
    path: '/',
    title: 'Reconciliation dashboard',
    description: 'Monitor trade matching and outstanding exceptions across recent runs.',
  },
  {
    path: '/import',
    title: 'Import trade feeds',
    description: 'Create a reconciliation run by uploading two CSV files.',
  },
  {
    path: '/reconciliation',
    title: 'Reconciliation results',
    description: 'Inspect comparisons for a completed reconciliation run.',
  },
  {
    path: '/exceptions',
    title: 'Exception details',
    description: 'Review a discrepancy and record the investigation outcome.',
  },
  {
    path: '/reports',
    title: 'Reconciliation reports',
    description: 'Export completed run results and review the latest report activity.',
  },
  {
    path: '/history',
    title: 'Run history',
    description: 'Browse previous reconciliation runs and inspect their outcomes.',
  },
] as const

function Icon({ name }: { name: IconName }) {
  const sharedProps = {
    'aria-hidden': true,
    fill: 'none',
    height: 20,
    stroke: 'currentColor',
    strokeLinecap: 'round' as const,
    strokeLinejoin: 'round' as const,
    strokeWidth: 1.7,
    viewBox: '0 0 24 24',
    width: 20,
  }

  switch (name) {
    case 'dashboard':
      return (
        <svg {...sharedProps}>
          <rect x="3" y="3" width="7" height="7" rx="1" />
          <rect x="14" y="3" width="7" height="7" rx="1" />
          <rect x="3" y="14" width="7" height="7" rx="1" />
          <rect x="14" y="14" width="7" height="7" rx="1" />
        </svg>
      )
    case 'import':
      return (
        <svg {...sharedProps}>
          <path d="M3 7.5h7l2 2H21v9H3z" />
          <path d="M12 12v5m-2-2 2 2 2-2" />
        </svg>
      )
    case 'reconciliation':
      return (
        <svg {...sharedProps}>
          <path d="M4 7h15l-3-3" />
          <path d="M20 17H5l3 3" />
          <path d="M19 7l-3 3M5 17l3-3" />
        </svg>
      )
    case 'exceptions':
      return (
        <svg {...sharedProps}>
          <path d="M12 3 22 20H2z" />
          <path d="M12 9v5m0 3h.01" />
        </svg>
      )
    case 'reports':
      return (
        <svg {...sharedProps}>
          <rect x="4" y="3" width="16" height="18" rx="1" />
          <path d="M8 8h8M8 12h8m-8 4h5" />
        </svg>
      )
    case 'history':
      return (
        <svg {...sharedProps}>
          <circle cx="12" cy="12" r="9" />
          <path d="M12 7v5l3 2" />
        </svg>
      )
  }
}

function Placeholder({ page }: { page: (typeof pages)[number] }) {
  return (
    <section className="placeholder-card" aria-label={`${page.title} preview`}>
      <div className="placeholder-mark" aria-hidden="true">
        <span />
        <span />
        <span />
      </div>
      <h2>{page.title}</h2>
      <p>The page workflow will be added in its dedicated frontend task.</p>
    </section>
  )
}

function WorkspaceShell() {
  const { pathname } = useLocation()
  const activePage = pages.find((page) => page.path === pathname) ?? pages[0]

  return (
    <div className="app-shell">
      <a className="skip-link" href="#main-content">Skip to main content</a>
      <aside className="sidebar">
        <Link className="brand" to="/" aria-label="ReconFlow home">
          <span className="brand-mark" aria-hidden="true">
            <svg viewBox="0 0 24 24" fill="none">
              <path d="m12 3 9 9-9 9-9-9z" />
              <path d="m9 12 2 2 4-4" />
            </svg>
          </span>
          <span>ReconFlow</span>
        </Link>

        <div className="nav-caption">Workspace</div>
        <nav className="primary-nav" aria-label="Main navigation">
          {navigation.map((item) => (
            <NavLink
              key={item.path}
              to={item.path}
              end={item.path === '/'}
              className={({ isActive }) => `nav-link${isActive ? ' active' : ''}`}
            >
              <Icon name={item.icon} />
              <span>{item.label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="profile">
          <div className="avatar" aria-hidden="true">OA</div>
          <div className="profile-copy">
            <strong>Ops Analyst</strong>
            <span>Demo workspace</span>
          </div>
        </div>
      </aside>

      <div className="main-column">
        <header className="topbar">
          <div className="breadcrumb">
            <span>Workspace</span>
            <span className="breadcrumb-separator">/</span>
            <span>{navigation.find((item) => item.path === pathname)?.label ?? activePage.title}</span>
          </div>
          {/* <span className="environment-badge">Demo environment</span> */}
        </header>

        <main id="main-content" className="workspace-content">
          <Routes>
            {pages.map((page) => (
              <Route
                key={page.path}
                path={page.path}
                element={
                  <>
                    <div className="page-heading">
                      <div>
                        <h1>{page.title}</h1>
                        <p>{page.description}</p>
                      </div>
                      {page.path === '/' && (
                        <Link className="button button-primary" to="/import">
                          <span aria-hidden="true">+</span> New run
                        </Link>
                      )}
                    </div>
                    {page.path === '/' ? (
                      <DashboardPage />
                    ) : page.path === '/import' ? (
                      <ImportPage />
                    ) : page.path === '/reconciliation' ? (
                      <ResultsPage />
                    ) : page.path === '/exceptions' ? (
                      <ExceptionReviewPage />
                    ) : page.path === '/history' ? (
                      <RunHistoryPage />
                    ) : page.path === '/reports' ? (
                      <ReportsPage />
                    ) : (
                      <Placeholder page={page} />
                    )}
                  </>
                }
              />
            ))}
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </main>
      </div>
    </div>
  )
}

function App() {
  return (
    <BrowserRouter>
      <WorkspaceShell />
    </BrowserRouter>
  )
}

export default App

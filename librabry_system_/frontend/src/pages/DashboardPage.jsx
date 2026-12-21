import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertMessage, EmptyState, Field, LoadingState, PageHeader, useFeedback } from '../components/Feedback.jsx';
import { errorMessage, reportApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';

const subscriptionColors = {
  ACTIVE: '#378558',
  GRACE: '#d49a32',
  EXPIRED: '#bc5249',
  CANCELLED: '#89938c',
  TRIAL: '#4b82b7',
  PAID: '#378558',
  PARTIALLY_PAID: '#d49a32',
  UNPAID: '#bc5249',
  PARTIALLY_REFUNDED: '#8d70b2',
  REFUNDED: '#89938c'
};

export default function DashboardPage() {
  const { user, libraryId } = useAuth();
  const isSuperAdmin = user?.roles?.includes('SUPER_ADMIN');
  const isAccountant = user?.roles?.includes('ACCOUNTANT') && !isSuperAdmin;
  const [summary, setSummary] = useState(null);
  const [charts, setCharts] = useState(null);
  const [dateRange, setDateRange] = useState(initialDateRange);
  const dateRangeRef = useRef(dateRange);
  dateRangeRef.current = dateRange;
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const { feedback, setFeedback } = useFeedback();

  const loadDashboard = useCallback(async (background = false, range = dateRangeRef.current) => {
    if (isAccountant || (isSuperAdmin && !libraryId)) {
      setLoading(false);
      setRefreshing(false);
      return;
    }
    if (background) setRefreshing(true);
    else setLoading(true);
    setFeedback(null);
    try {
      const [dashboard, chartData] = await Promise.all([
        reportApi.dashboard(libraryId),
        reportApi.dashboardCharts(libraryId, range.from, range.to)
      ]);
      setSummary(dashboard.summary);
      setCharts(chartData);
    } catch (error) {
      console.error('Dashboard statistics request failed', {
        path: error.config?.url,
        status: error.response?.status,
        errorCode: error.response?.data?.errorCode,
        message: error.response?.data?.message
      });
      setFeedback({ kind: 'danger', message: errorMessage(error) });
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, [isAccountant, isSuperAdmin, libraryId, setFeedback]);

  useEffect(() => {
    void loadDashboard();
  }, [loadDashboard]);

  if (loading) return <LoadingState label="Loading your dashboard…" />;
  if (isSuperAdmin && !libraryId) return <><PageHeader title="Supreme Library dashboard" /><div className="panel"><p>The library workspace is not configured yet.</p><Link className="btn btn-primary" to="/libraries">Set up Supreme Library</Link></div></>;
  if (isAccountant) return <><PageHeader title="Welcome to the workspace" description="Use financial reports to review collections, refunds and balances." /><div className="quick-links"><Link className="action-card" to="/payments"><strong>Payment history</strong><span>Find collections, refunds and receipts.</span></Link><Link className="action-card" to="/reports"><strong>Financial reports</strong><span>Review collections and outstanding balances.</span></Link></div></>;

  const seats = [
    { label: 'Available', value: summary?.availableSeats || 0, color: '#378558' },
    { label: 'Occupied', value: summary?.occupiedSeats || 0, color: '#bc5249' }
  ];
  const subscriptions = (charts?.subscriptionStatuses || []).map((item) => ({
    label: statusLabel(item.status), value: item.count, color: subscriptionColors[item.status] || '#8a8f9a'
  }));
  const registrationPoints = charts?.candidateRegistrations || [];
  const attendancePoints = charts?.attendance || [];
  const revenuePoints = charts?.monthlyRevenue || [];

  return (
    <>
      <PageHeader
        title="Library dashboard"
        description="A clear overview of membership, seating, attendance and collections."
        actions={<button className="btn btn-outline-primary" onClick={() => loadDashboard(true)} disabled={refreshing}>
          {refreshing ? 'Refreshing…' : 'Refresh'}
        </button>}
      />
      <AlertMessage kind={feedback?.kind || 'danger'} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      {!summary ? <div className="panel"><EmptyState title="Dashboard statistics are unavailable" message="Refresh to try loading current library data." /></div> : (
        <>
          <section className="dashboard-stats" aria-label="Library statistics">
            <Metric label="Total candidates" value={number(summary.totalCandidates)} tone="green" />
            <Metric label="Active candidates" value={number(summary.activeCandidates)} tone="green" />
            <Metric label="Candidates on trial" value={number(summary.trialCandidates)} tone="gold" />
            <Metric label="Active subscriptions" value={number(summary.activeSubscriptions)} tone="green" />
            <Metric label="Expired subscriptions" value={number(summary.expiredSubscriptions)} tone="red" />
            <Metric label="Total seats" value={number(summary.totalSeats)} tone="green" />
            <Metric label="Available seats" value={number(summary.availableSeats)} tone="green" />
            <Metric label="Occupied seats" value={number(summary.occupiedSeats)} tone="red" />
            <Metric label="Today's check-ins" value={number(summary.todayCheckIns)} tone="green" />
            <Metric label="Today's check-outs" value={number(summary.todayCheckOuts)} tone="gold" />
            <Metric label="Today's revenue" value={currency(summary.todayCollections)} tone="green" />
            <Metric label="Pending payments" value={number(summary.pendingPayments)} tone="gold"
              detail={`${currency(summary.outstandingPayments)} outstanding`} />
          </section>

          <section className="dashboard-chart-section">
            <div className="dashboard-chart-heading">
              <div><h2>Trends and distributions</h2><p>Charts use the selected period and live library records.</p></div>
              <div className="dashboard-date-filters">
                <Field label="From"><input className="form-control" type="date" value={dateRange.from}
                  onChange={(event) => setDateRange((range) => ({ ...range, from: event.target.value }))} /></Field>
                <Field label="To"><input className="form-control" type="date" value={dateRange.to}
                  onChange={(event) => setDateRange((range) => ({ ...range, to: event.target.value }))} /></Field>
                <button className="btn btn-primary" disabled={refreshing || !validRange(dateRange)}
                  onClick={() => loadDashboard(true, dateRange)}>Apply dates</button>
              </div>
            </div>

            {charts && <>
              <div className="dashboard-chart-grid">
                <ChartPanel title="Candidate registrations" subtitle="New registrations by day">
                  <LineChart points={registrationPoints.map((point) => ({
                    label: dateLabel(point.date), value: point.registrations
                  }))} color="#3e8164" seriesLabel="Registrations" />
                </ChartPanel>
                <ChartPanel title="Available vs occupied seats" subtitle="Current database-backed seat counts">
                  <DonutChart segments={seats} totalValue={summary.totalSeats}
                    centerValue={number(summary.totalSeats)} centerLabel="total seats" />
                </ChartPanel>
                <ChartPanel title="Monthly revenue" subtitle="Net collections by month">
                  <BarChart points={revenuePoints.map((point) => ({
                    label: monthLabel(point.month), value: Number(point.revenue || 0)
                  }))} />
                </ChartPanel>
                <ChartPanel title="Attendance" subtitle="Daily check-ins and check-outs">
                  <MultiLineChart points={attendancePoints.map((point) => ({
                    label: dateLabel(point.date), checkIns: point.checkIns, checkOuts: point.checkOuts
                  }))} />
                </ChartPanel>
                <ChartPanel title="Subscription status" subtitle="Subscriptions and active trials">
                  <DonutChart segments={subscriptions} centerValue={number(subscriptions.reduce((sum, item) => sum + item.value, 0))}
                    centerLabel="records" />
                </ChartPanel>
              </div>
              {!registrationPoints.some((point) => point.registrations)
                && !attendancePoints.some((point) => point.checkIns || point.checkOuts)
                && !revenuePoints.some((point) => Number(point.revenue))
                && <p className="dashboard-range-empty">No activity was recorded in the selected date range.</p>}
            </>}
          </section>
        </>
      )}

      <div className="section-heading"><h2>Common tasks</h2><p>Go straight to the work you do most.</p></div>
      <div className="quick-links">
        <Link className="action-card" to="/candidates"><strong>Find a candidate</strong><span>Search, register or update a candidate.</span></Link>
        <Link className="action-card" to="/facilities"><strong>Manage floors and rooms</strong><span>Review library spaces and setup.</span></Link>
        <Link className="action-card" to="/seats"><strong>Manage seats</strong><span>Check availability and manage allocations.</span></Link>
        <Link className="action-card" to="/attendance"><strong>Record attendance</strong><span>Check a candidate in or out.</span></Link>
        <Link className="action-card" to="/payments"><strong>Register a payment</strong><span>Record a payment and provide a receipt.</span></Link>
      </div>
    </>
  );
}

function Metric({ label, value, tone, detail }) {
  return <article className={`dashboard-metric metric-${tone}`}>
    <span>{label}</span><strong>{value}</strong>{detail && <small>{detail}</small>}
  </article>;
}

function ChartPanel({ title, subtitle, children }) {
  return <article className="dashboard-chart-panel panel">
    <div><h3>{title}</h3><p>{subtitle}</p></div>
    {children}
  </article>;
}

function LineChart({ points, color, seriesLabel }) {
  const values = points.map((point) => point.value);
  const max = Math.max(1, ...values);
  const positions = chartPositions(values, max);
  const path = positions.map(([x, y], index) => `${index ? 'L' : 'M'} ${x} ${y}`).join(' ');
  return <div className="chart-plot">
    {points.length ? <svg viewBox="0 0 640 230" role="img" aria-label={`${seriesLabel} by date`}>
      <ChartGrid />
      <path d={path} fill="none" stroke={color} strokeWidth="3" strokeLinejoin="round" strokeLinecap="round" />
      {positions.map(([x, y], index) => <circle key={points[index].label} cx={x} cy={y} r="3.5" fill={color}>
        <title>{`${points[index].label}: ${points[index].value} ${seriesLabel.toLowerCase()}`}</title>
      </circle>)}
      <ChartLabels points={points} />
    </svg> : <EmptyState title="No registration data" message="There are no registrations in this range." />}
  </div>;
}

function MultiLineChart({ points }) {
  const max = Math.max(1, ...points.flatMap((point) => [point.checkIns, point.checkOuts]));
  const checkInPositions = chartPositions(points.map((point) => point.checkIns), max);
  const checkOutPositions = chartPositions(points.map((point) => point.checkOuts), max);
  const pathFor = (positions) => positions.map(([x, y], index) => `${index ? 'L' : 'M'} ${x} ${y}`).join(' ');
  return <div className="chart-plot">
    {points.length ? <>
      <div className="chart-legend"><span><i className="chart-checkin" />Check-ins</span><span><i className="chart-checkout" />Check-outs</span></div>
      <svg viewBox="0 0 640 230" role="img" aria-label="Daily check-ins and check-outs">
        <ChartGrid />
        <path d={pathFor(checkInPositions)} fill="none" stroke="#3e8164" strokeWidth="3" />
        <path d={pathFor(checkOutPositions)} fill="none" stroke="#d49a32" strokeWidth="3" />
        {points.map((point, index) => <g key={point.label}>
          <circle cx={checkInPositions[index][0]} cy={checkInPositions[index][1]} r="3">
            <title>{`${point.label}: ${point.checkIns} check-ins`}</title>
          </circle>
          <circle className="chart-point-checkout" cx={checkOutPositions[index][0]} cy={checkOutPositions[index][1]} r="3">
            <title>{`${point.label}: ${point.checkOuts} check-outs`}</title>
          </circle>
        </g>)}
        <ChartLabels points={points} />
      </svg>
    </> : <EmptyState title="No attendance data" message="There is no attendance in this range." />}
  </div>;
}

function BarChart({ points }) {
  const max = Math.max(1, ...points.map((point) => point.value));
  const slot = points.length ? 560 / points.length : 560;
  return <div className="chart-plot">
    {points.length ? <svg viewBox="0 0 640 230" role="img" aria-label="Monthly revenue">
      <ChartGrid />
      {points.map((point, index) => {
        const height = Math.max(point.value > 0 ? 2 : 0, (point.value / max) * 145);
        const x = 56 + slot * index + slot * .2;
        const width = Math.min(42, slot * .6);
        return <g key={point.label}>
          <rect x={x} y={190 - height} width={width} height={height} rx="5" fill="#3e8164">
            <title>{`${point.label}: ${currency(point.value)}`}</title>
          </rect>
          <text x={x + width / 2} y="216" textAnchor="middle">{point.label}</text>
        </g>;
      })}
    </svg> : <EmptyState title="No revenue data" message="There are no collections in this range." />}
  </div>;
}

function DonutChart({ segments, centerValue, centerLabel, totalValue }) {
  const segmentTotal = segments.reduce((sum, item) => sum + item.value, 0);
  const total = totalValue ?? segmentTotal;
  const circumference = 2 * Math.PI * 58;
  let offset = 0;
  return <div className="donut-chart-wrap">
    {segmentTotal ? <svg className="donut-chart" viewBox="0 0 180 180" role="img" aria-label="Status distribution">
      <circle cx="90" cy="90" r="58" fill="none" stroke="#edf1eb" strokeWidth="24" />
      {segments.filter((item) => item.value > 0).map((segment) => {
        const length = (segment.value / Math.max(total, segmentTotal)) * circumference;
        const dashOffset = -offset;
        offset += length;
        return <circle key={segment.label} cx="90" cy="90" r="58" fill="none" stroke={segment.color}
          strokeWidth="24" strokeDasharray={`${length} ${circumference - length}`} strokeDashoffset={dashOffset}
          transform="rotate(-90 90 90)">
          <title>{`${segment.label}: ${segment.value}`}</title>
        </circle>;
      })}
      <text className="donut-center-value" x="90" y="88" textAnchor="middle">{centerValue}</text>
      <text className="donut-center-label" x="90" y="108" textAnchor="middle">{centerLabel}</text>
    </svg> : <div className="donut-empty"><strong>0</strong><span>{centerLabel}</span></div>}
    <div className="donut-legend">{segments.map((segment) => <span key={segment.label}>
      <i style={{ backgroundColor: segment.color }} />{segment.label}<strong>{number(segment.value)}</strong>
    </span>)}</div>
  </div>;
}

function ChartGrid() {
  return <>
    {[45, 90, 135, 180].map((y) => <line key={y} x1="52" x2="620" y1={y} y2={y} className="chart-grid-line" />)}
  </>;
}

function ChartLabels({ points }) {
  const stride = Math.max(1, Math.ceil(points.length / 6));
  return points.map((point, index) => index % stride === 0 || index === points.length - 1
    ? <text key={point.label} x={chartX(index, points.length)} y="216" textAnchor="middle">{point.label}</text>
    : null);
}

function chartPositions(values, max) {
  return values.map((value, index) => [chartX(index, values.length), 180 - (value / max) * 145]);
}

function chartX(index, count) {
  return count < 2 ? 336 : 56 + (index / (count - 1)) * 560;
}

function initialDateRange() {
  const to = dateInIndia(new Date());
  const from = new Date(`${to}T12:00:00Z`);
  from.setUTCDate(from.getUTCDate() - 29);
  return { from: dateInIndia(from), to };
}

function dateInIndia(date) {
  const parts = new Map(new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Kolkata', year: 'numeric', month: '2-digit', day: '2-digit'
  }).formatToParts(date).map(({ type, value }) => [type, value]));
  return `${parts.get('year')}-${parts.get('month')}-${parts.get('day')}`;
}

function validRange(range) {
  return Boolean(range.from && range.to && range.from <= range.to);
}

function dateLabel(value) {
  const date = new Date(`${value}T12:00:00Z`);
  return new Intl.DateTimeFormat('en-IN', { timeZone: 'Asia/Kolkata', day: '2-digit', month: 'short' }).format(date);
}

function monthLabel(value) {
  const date = new Date(`${value}T12:00:00Z`);
  return new Intl.DateTimeFormat('en-IN', { timeZone: 'Asia/Kolkata', month: 'short', year: '2-digit' }).format(date);
}

function statusLabel(value) {
  return String(value || '').toLowerCase().replaceAll('_', ' ').replace(/\b\w/g, (letter) => letter.toUpperCase());
}

function number(value) {
  return Number(value || 0).toLocaleString('en-IN');
}

function currency(amount) {
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 0 }).format(Number(amount || 0));
}

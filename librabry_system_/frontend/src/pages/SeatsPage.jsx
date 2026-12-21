import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { AlertMessage, EmptyState, Field, LoadingState, PageHeader, useFeedback } from '../components/Feedback.jsx';
import { allocationApi, attendanceApi, candidateApi, errorMessage, facilityApi, subscriptionApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';
import { formatAttendanceDate, formatAttendanceDateTime } from '../utils/dateTime.js';

const blankSeat = {
  seatNumber: '', seatType: 'STANDARD', status: 'AVAILABLE', description: '',
  rowLabel: '', blockNumber: '', columnNumber: ''
};
const blankBulk = { rowCount: 5, seatsPerRow: 12, seatsPerBlock: 4, prefix: '' };
const statusNames = {
  AVAILABLE: 'Available',
  ASSIGNED: 'Reserved',
  OCCUPIED: 'Occupied',
  MAINTENANCE: 'Maintenance',
  INACTIVE: 'Unavailable'
};

export default function SeatsPage() {
  const { libraryId, user } = useAuth();
  const [searchParams] = useSearchParams();
  const requestedFloorId = searchParams.get('floorId') || '';
  const requestedRoomId = searchParams.get('roomId') || '';
  const roles = user?.roles || [];
  const canManage = roles.some((role) => ['SUPER_ADMIN', 'LIBRARY_ADMIN'].includes(role));
  const canAllocate = roles.some((role) => ['SUPER_ADMIN', 'LIBRARY_ADMIN', 'RECEPTIONIST'].includes(role));
  const [data, setData] = useState({ floors: [], rooms: [], seats: [] });
  const [selectedFloorId, setSelectedFloorId] = useState(requestedFloorId);
  const [selectedRoomId, setSelectedRoomId] = useState(requestedRoomId);
  const [selectedSeatId, setSelectedSeatId] = useState('');
  const [seatQuery, setSeatQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('');
  const [candidateQuery, setCandidateQuery] = useState('');
  const [candidateRows, setCandidateRows] = useState([]);
  const [candidateId, setCandidateId] = useState('');
  const [candidateSearching, setCandidateSearching] = useState(false);
  const [candidateSearchComplete, setCandidateSearchComplete] = useState(false);
  const [candidateEligibility, setCandidateEligibility] = useState(null);
  const [eligibilityLoading, setEligibilityLoading] = useState(false);
  const [allocating, setAllocating] = useState(false);
  const [seatForm, setSeatForm] = useState(blankSeat);
  const [bulkForm, setBulkForm] = useState(blankBulk);
  const [editSeat, setEditSeat] = useState(false);
  const [showBulk, setShowBulk] = useState(false);
  const [showSingle, setShowSingle] = useState(false);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [loadError, setLoadError] = useState('');
  const [saving, setSaving] = useState(false);
  const loadRequest = useRef(0);
  const manualRefreshRequest = useRef(0);
  const componentMounted = useRef(false);
  const initialLocationApplied = useRef(false);
  const selection = useRef({ floorId: '', roomId: '' });
  const seatDetailsRef = useRef(null);
  const roomSectionRef = useRef(null);
  const seatMapRef = useRef(null);
  const eligibilityRequest = useRef(0);
  selection.current = { floorId: selectedFloorId, roomId: selectedRoomId };
  const { feedback, setFeedback, run } = useFeedback();

  useEffect(() => {
    componentMounted.current = true;
    return () => { componentMounted.current = false; };
  }, []);

  const load = useCallback(async (background = false, manual = false) => {
    if (!libraryId) return;
    const requestId = ++loadRequest.current;
    const manualRequestId = manual ? ++manualRefreshRequest.current : 0;
    if (!background) setLoading(true);
    if (manual) setRefreshing(true);
    try {
      const { floorId, roomId } = selection.current;
      const result = await facilityApi.seatMap(libraryId, {
        floorId: floorId || undefined,
        roomId: roomId || undefined
      });
      if (componentMounted.current && requestId === loadRequest.current) {
        setData(result);
        setLoadError('');
        setSelectedSeatId((current) => result.seats.some((seat) => seat.id === current) ? current : '');
      }
    } catch (error) {
      if (componentMounted.current && requestId === loadRequest.current) {
        setLoadError(errorMessage(error));
      }
    } finally {
      if (componentMounted.current) {
        if (requestId === loadRequest.current) setLoading(false);
        if (manual && manualRequestId === manualRefreshRequest.current) setRefreshing(false);
      }
    }
  }, [libraryId]);

  useEffect(() => { void load(); }, [load, selectedFloorId, selectedRoomId]);

  useEffect(() => {
    if (!data.floors.length) return;
    const requestedRoom = !initialLocationApplied.current && requestedRoomId
      ? data.rooms.find((room) => room.id === requestedRoomId)
      : null;
    const requestedFloor = !initialLocationApplied.current && requestedFloorId
      ? data.floors.find((item) => item.id === requestedFloorId)
      : null;
    const floor = requestedFloor
      || (requestedRoom && data.floors.find((item) => item.id === requestedRoom.floorId))
      || data.floors.find((item) => item.id === selectedFloorId)
      || data.floors[0];
    const validRoom = (requestedRoom?.floorId === floor.id ? requestedRoom : null)
      || data.rooms.find((room) => room.id === selectedRoomId && room.floorId === floor.id)
      || data.rooms.find((room) => room.floorId === floor.id);
    initialLocationApplied.current = true;
    if (selectedFloorId !== floor.id) setSelectedFloorId(floor.id);
    if ((validRoom?.id || '') !== selectedRoomId) setSelectedRoomId(validRoom?.id || '');
  }, [data.floors, data.rooms, requestedFloorId, requestedRoomId, selectedFloorId, selectedRoomId]);

  useEffect(() => {
    if (!selectedSeatId || !seatDetailsRef.current) return;
    seatDetailsRef.current.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }, [selectedSeatId]);

  useEffect(() => {
    if (!selectedRoomId) return undefined;
    const timer = window.setInterval(() => {
      if (document.visibilityState === 'visible') void load(true);
    }, 5000);
    return () => window.clearInterval(timer);
  }, [load, selectedRoomId]);

  const activeFloorRooms = useMemo(
    () => data.rooms.filter((room) => room.floorId === selectedFloorId),
    [data.rooms, selectedFloorId]
  );
  const floor = data.floors.find((item) => item.id === selectedFloorId);
  const room = data.rooms.find((item) => item.id === selectedRoomId);
  const selectedSeat = data.seats.find((seat) => seat.id === selectedSeatId);
  const counts = room || {
    totalSeats: 0, availableSeats: 0, assignedSeats: 0, occupiedSeats: 0, unavailableSeats: 0
  };
  const matchingSeatIds = useMemo(() => {
    const query = seatQuery.trim().toLocaleLowerCase();
    return new Set(data.seats.filter((seat) => {
      const matchesStatus = !statusFilter || (statusFilter === 'UNAVAILABLE'
        ? ['INACTIVE', 'MAINTENANCE'].includes(seat.status)
        : seat.status === statusFilter);
      const haystack = [
        seat.seatNumber, seat.candidateName, seat.candidateCode
      ].filter(Boolean).join(' ').toLocaleLowerCase();
      return matchesStatus && (!query || haystack.includes(query));
    }).map((seat) => seat.id));
  }, [data.seats, seatQuery, statusFilter]);
  const rows = useMemo(() => groupSeats(data.seats), [data.seats]);
  const hasSeatFilter = Boolean(seatQuery.trim() || statusFilter);

  const selectFloor = (floorId) => {
    setSelectedFloorId(floorId);
    setSelectedRoomId(data.rooms.find((item) => item.floorId === floorId)?.id || '');
    setSelectedSeatId('');
    setData((current) => ({ ...current, rooms: [], seats: [] }));
    setShowSingle(false);
    setShowBulk(false);
    setSeatForm(blankSeat);
    window.setTimeout(() => {
      roomSectionRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }, 0);
  };

  const selectRoom = (roomId) => {
    setSelectedRoomId(roomId);
    setSelectedSeatId('');
    setData((current) => ({ ...current, seats: [] }));
    setShowSingle(false);
    setShowBulk(false);
    setSeatForm(blankSeat);
    window.setTimeout(() => {
      seatMapRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }, 0);
  };

  const selectSeat = (seat) => {
    eligibilityRequest.current += 1;
    setEligibilityLoading(false);
    setSelectedSeatId(seat.id);
    setEditSeat(false);
    setCandidateId('');
    setCandidateRows([]);
    setCandidateSearchComplete(false);
    setCandidateEligibility(null);
    setCandidateQuery('');
    setFeedback(null);
  };

  const loadCandidateEligibility = async (id) => {
    setCandidateId(id);
    setCandidateEligibility(null);
    const requestId = ++eligibilityRequest.current;
    if (!id) {
      setEligibilityLoading(false);
      return;
    }
    setEligibilityLoading(true);
    const [subscriptionResult, trialResult] = await Promise.allSettled([
      subscriptionApi.current(libraryId, id),
      subscriptionApi.trial(libraryId, id)
    ]);
    if (requestId !== eligibilityRequest.current) return;
    setEligibilityLoading(false);

    const subscriptionMissing = subscriptionResult.status === 'rejected'
      && subscriptionResult.reason?.response?.status === 404;
    const trialMissing = trialResult.status === 'rejected'
      && trialResult.reason?.response?.status === 404;
    const unexpectedError = [subscriptionResult, trialResult].find((result) =>
      result.status === 'rejected'
      && result.reason?.response?.status !== 404
    );
    if (unexpectedError) {
      setCandidateEligibility({ status: 'ERROR' });
      setFeedback({ kind: 'danger', message: errorMessage(unexpectedError.reason) });
      return;
    }

    const subscription = subscriptionResult.status === 'fulfilled' ? subscriptionResult.value : null;
    const trial = trialResult.status === 'fulfilled' ? trialResult.value : null;
    const now = Date.now();
    const trialEligible = trial
      && Date.parse(trial.startedAt) <= now
      && now < Date.parse(trial.expiresAt);
    const gracePeriodMs = 3 * 24 * 60 * 60 * 1000;
    const subscriptionEligible = subscription
      && Date.parse(subscription.startsAt) <= now
      && now < Date.parse(subscription.expiresAt) + gracePeriodMs;
    setCandidateEligibility({
      status: trialEligible || subscriptionEligible ? 'ELIGIBLE' : 'INELIGIBLE',
      subscription,
      trial,
      subscriptionMissing,
      trialMissing
    });
  };

  const searchCandidates = async () => {
    const query = candidateQuery.trim();
    if (!query || !canAllocate) return;
    setCandidateSearching(true);
    setCandidateRows([]);
    setCandidateId('');
    try {
      const result = await run(() => candidateApi.list(libraryId, {
        q: query, page: 0, size: 20, status: 'ACTIVE'
      }));
      if (result) {
        setCandidateRows(result.items || []);
        setCandidateSearchComplete(true);
      }
    } finally {
      setCandidateSearching(false);
    }
  };

  const assignSeat = async () => {
    if (!canAllocate || !candidateId || selectedSeat?.status !== 'AVAILABLE') return;
    const selectedCandidate = candidateRows.find((candidate) => candidate.id === candidateId);
    if (!selectedCandidate || candidateEligibility?.status !== 'ELIGIBLE') return;
    const confirmed = window.confirm(
      `Assign seat ${selectedSeat.seatNumber} in ${room?.name} on ${floor?.name} to ${selectedCandidate.fullName} (${selectedCandidate.candidateId})?\n\nAssignment starts immediately after confirmation.`
    );
    if (!confirmed) return;
    setAllocating(true);
    try {
      const result = await run(
        () => allocationApi.allocate(libraryId, candidateId, selectedSeat.id),
        `Seat ${selectedSeat.seatNumber} assigned successfully.`
      );
      if (result) {
        setCandidateId('');
        setCandidateRows([]);
        setCandidateSearchComplete(false);
        setCandidateEligibility(null);
        setCandidateQuery('');
        await load(true);
      }
    } finally {
      setAllocating(false);
    }
  };

  const releaseSeat = async () => {
    if (!selectedSeat?.candidateId || !window.confirm(`Release ${selectedSeat.seatNumber} from ${selectedSeat.candidateName}?`)) return;
    const result = await run(
      () => allocationApi.release(libraryId, selectedSeat.candidateId, 'Released from visual seat management.'),
      'Seat allocation released.'
    );
    if (result) await load(true);
  };

  const checkOut = async () => {
    if (!selectedSeat?.candidateId) return;
    const result = await run(
      () => attendanceApi.checkOut(libraryId, selectedSeat.candidateId),
      'Candidate checked out. The seat remains reserved.'
    );
    if (result) await load(true);
  };

  const checkIn = async () => {
    if (!selectedSeat?.candidateId) return;
    const result = await run(
      () => attendanceApi.checkIn(libraryId, selectedSeat.candidateId),
      'Candidate checked in. The seat is now occupied.'
    );
    if (result) await load(true);
  };

  const updateSeat = async (event) => {
    event.preventDefault();
    if (!selectedSeat) return;
    if (hasPartialPosition(seatForm)) {
      setFeedback({ kind: 'danger', message: 'Enter the row, aisle block and column together, or leave all three blank.' });
      return;
    }
    setSaving(true);
    const positioned = seatForm.rowLabel && seatForm.blockNumber && seatForm.columnNumber;
    const result = await run(() => facilityApi.updateSeat(libraryId, selectedSeat.id, {
      seatNumber: seatForm.seatNumber,
      seatType: seatForm.seatType,
      status: seatForm.status || null,
      description: seatForm.description || null,
      rowLabel: seatForm.rowLabel || null,
      blockNumber: positioned ? Number(seatForm.blockNumber) : null,
      columnNumber: positioned ? Number(seatForm.columnNumber) : null
    }), 'Seat information saved.');
    if (result) {
      setEditSeat(false);
      await load(true);
    }
    setSaving(false);
  };

  const createSeat = async (event) => {
    event.preventDefault();
    if (!selectedRoomId) return;
    if (hasPartialPosition(seatForm)) {
      setFeedback({ kind: 'danger', message: 'Enter the row, aisle block and column together, or leave all three blank.' });
      return;
    }
    setSaving(true);
    const positioned = seatForm.rowLabel && seatForm.blockNumber && seatForm.columnNumber;
    const result = await run(() => facilityApi.createSeat(libraryId, selectedRoomId, {
      ...seatForm,
      status: 'AVAILABLE',
      rowLabel: positioned ? seatForm.rowLabel : null,
      blockNumber: positioned ? Number(seatForm.blockNumber) : null,
      columnNumber: positioned ? Number(seatForm.columnNumber) : null
    }), 'Seat created.');
    if (result) {
      setSeatForm(blankSeat);
      await load(true);
      setSelectedSeatId(result.id);
    }
    setSaving(false);
  };

  const openSingleSeatForm = () => {
    const rowLabel = rowName(nextRowIndex(data.seats));
    setSeatForm({
      ...blankSeat,
      seatNumber: `${rowLabel}01`,
      rowLabel,
      blockNumber: '1',
      columnNumber: '1'
    });
    setShowSingle(true);
    setShowBulk(false);
    setEditSeat(false);
  };

  const createBulkSeats = async (event) => {
    event.preventDefault();
    if (!selectedRoomId) return;
    const rowCount = Number(bulkForm.rowCount);
    const seatsPerRow = Number(bulkForm.seatsPerRow);
    const seatsPerBlock = Number(bulkForm.seatsPerBlock);
    if (rowCount * seatsPerRow > 500) {
      setFeedback({ kind: 'danger', message: 'A single bulk request can create at most 500 seats.' });
      return;
    }
    const seats = [];
    const firstRowIndex = nextRowIndex(data.seats);
    for (let rowIndex = 0; rowIndex < rowCount; rowIndex += 1) {
      const rowLabel = rowName(firstRowIndex + rowIndex);
      for (let seatIndex = 0; seatIndex < seatsPerRow; seatIndex += 1) {
        const serial = seatIndex + 1;
        seats.push({
          seatNumber: `${bulkForm.prefix}${rowLabel}${String(serial).padStart(2, '0')}`,
          seatType: 'STANDARD',
          status: 'AVAILABLE',
          rowLabel,
          blockNumber: Math.floor(seatIndex / seatsPerBlock) + 1,
          columnNumber: (seatIndex % seatsPerBlock) + 1,
          description: null
        });
      }
    }
    setSaving(true);
    const result = await run(
      () => facilityApi.createSeatsBulk(libraryId, selectedRoomId, seats),
      `${seats.length} seats created.`
    );
    if (result) {
      await load(true);
      setShowBulk(false);
    }
    setSaving(false);
  };

  const changeSeatStatus = async (seat, nextStatus) => {
    const result = await run(() => facilityApi.updateSeat(libraryId, seat.id, {
      seatNumber: seat.seatNumber,
      seatType: seat.seatType,
      status: nextStatus,
      description: seat.description,
      rowLabel: seat.rowLabel,
      blockNumber: seat.blockNumber,
      columnNumber: seat.columnNumber
    }), nextStatus === 'AVAILABLE' ? 'Seat reactivated.' : 'Seat marked unavailable.');
    if (result) await load(true);
  };

  const startEdit = () => {
    if (!selectedSeat || !canManage) return;
    setSeatForm({
      seatNumber: selectedSeat.seatNumber,
      seatType: selectedSeat.seatType,
      status: ['ASSIGNED', 'OCCUPIED'].includes(selectedSeat.status) ? '' : selectedSeat.seatStatus,
      description: selectedSeat.description || '',
      rowLabel: selectedSeat.rowLabel || '',
      blockNumber: selectedSeat.blockNumber || '',
      columnNumber: selectedSeat.columnNumber || ''
    });
    setEditSeat(true);
  };

  return (
    <>
      <PageHeader
        title="Manage seats"
        description="Choose a floor, choose a room, then select a green seat to assign a student."
        actions={<button type="button" className="btn btn-outline-primary" onClick={() => void load(true, true)} disabled={refreshing}>
          {refreshing ? 'Updating…' : 'Refresh seats'}
        </button>}
      />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      <AlertMessage kind="danger">{loadError}</AlertMessage>
      {loading && !data.floors.length ? <LoadingState label="Loading floors, rooms and seats…" /> : (
        <>
          {!data.floors.length && <div className="panel mb-4">
            <EmptyState title="No active floors" message="Create an active floor and room before managing the seating layout." />
            {canManage && <Link to="/facilities" className="btn btn-primary">Set up floors and rooms</Link>}
          </div>}
          {data.floors.length > 0 && (
            <>
              <section className="seat-location-panel panel">
                <div className="seat-location-heading">
                  <div><span className="eyebrow">STEP 1</span><h2>Choose a floor</h2><p className="seat-simple-help">Then choose a room below.</p></div>
                  <span className="seat-live-indicator"><i /> Updates every 5 seconds</span>
                </div>
                <div className="floor-selector" role="tablist" aria-label="Active library floors">
                  {data.floors.map((item) => (
                    <button
                      type="button"
                      role="tab"
                      aria-selected={item.id === selectedFloorId}
                      className={`floor-card${item.id === selectedFloorId ? ' selected' : ''}`}
                      key={item.id}
                      onClick={() => selectFloor(item.id)}
                    >
                      <strong>{item.name}</strong><span>Floor {item.floorNumber}</span>
                      <small>{item.totalRooms} rooms · {item.totalSeats} seats</small>
                    </button>
                  ))}
                </div>
              </section>

              {floor && <section className="seat-room-section" ref={roomSectionRef}>
                <div className="seat-location-heading">
                  <div><span className="eyebrow">STEP 2</span><h2>Choose a room on {floor.name}</h2><p className="seat-simple-help">Select a room to see its seats.</p></div>
                  {canManage && <Link to="/facilities" className="btn btn-sm btn-outline-primary">Manage floors &amp; rooms</Link>}
                </div>
                {activeFloorRooms.length ? <div className="room-card-grid">
                  {activeFloorRooms.map((item) => (
                  <button
                    type="button"
                    key={item.id}
                    className={`room-seat-card${item.id === selectedRoomId ? ' selected' : ''}`}
                    aria-pressed={item.id === selectedRoomId}
                    onClick={() => selectRoom(item.id)}
                  >
                    <div>
                      <span className="room-card-title">{item.name}</span>
                      <span className="room-card-count"><strong>{item.totalSeats}</strong> seats</span>
                      <span className="room-mini-counts">
                        <i className="status-green" />{item.availableSeats} available
                        <i className="status-reserved" />{item.assignedSeats} reserved
                        <i className="status-red" />{item.occupiedSeats} occupied
                        <i className="status-grey" />{item.unavailableSeats} unavailable
                      </span>
                      <span className="room-card-action">{item.id === selectedRoomId ? 'Selected · view seats below' : 'Choose this room'}</span>
                    </div>
                    </button>
                  ))}
                </div> : <div className="panel"><EmptyState title="No active rooms on this floor" message="Choose another floor or add a room to this floor." /></div>}
              </section>}

              {room && (
                <>
                  <section className="room-seat-summary panel">
                    <div className="room-summary-heading">
                      <div><span className="eyebrow">STEP 3</span><h2>{room.name}</h2><p>{floor?.name} · Floor {floor?.floorNumber}</p></div>
                      <div className="occupancy-meter" aria-label={`${occupancyPercent(room)} percent occupied`}>
                        <strong>{occupancyPercent(room)}%</strong><span>occupied</span>
                      </div>
                    </div>
                    <div className="seat-stat-row">
                      <SeatStat label="Total seats" value={room.totalSeats} tone="total" />
                      <SeatStat label="Available" value={room.availableSeats} tone="available" />
                      <SeatStat label="Reserved" value={room.assignedSeats} tone="assigned" />
                      <SeatStat label="Occupied" value={room.occupiedSeats} tone="occupied" />
                      <SeatStat label="Unavailable" value={room.unavailableSeats} tone="unavailable" />
                    </div>
                    <div className="seat-legend">
                      <Legend color="available" label="Available" />
                      <Legend color="assigned" label="Reserved" />
                      <Legend color="occupied" label="Occupied" />
                      <Legend color="unavailable" label="Maintenance / inactive" />
                    </div>
                  </section>

                  {canManage && <section className="panel seat-create-start">
                    <div>
                      <span className="eyebrow">ADD SEATS</span>
                      <h2>Add seats to {room.name}</h2>
                      <p>Choose one seat or add a full row.</p>
                    </div>
                    <div className="seat-create-actions">
                      <button type="button" className="btn btn-primary" onClick={openSingleSeatForm} disabled={loading}>
                        Add one seat
                      </button>
                      <button type="button" className="btn btn-outline-primary" onClick={() => { setShowBulk(true); setShowSingle(false); setEditSeat(false); }} disabled={loading}>
                        Add a row layout
                      </button>
                    </div>
                  </section>}

                  {canManage && (showBulk || showSingle) && <section className="panel seat-create-panel">
                    <div className="seat-location-heading">
                      <div>
                        <span className="eyebrow">{room.name}</span>
                        <h2>{showBulk ? 'Add seats in rows' : 'Add one seat'}</h2>
                        <p>{showBulk
                          ? 'The new rows continue after this room’s existing rows. No current seats will be overwritten.'
                          : 'The seat number and position are suggested from this room’s current layout. You can edit them before saving.'}</p>
                      </div>
                      <button type="button" className="btn btn-sm btn-outline-secondary" onClick={() => { setShowBulk(false); setShowSingle(false); }}>
                        Cancel
                      </button>
                    </div>
                    {showBulk ? <form className="seat-bulk-form" onSubmit={createBulkSeats}>
                      <Field label="Number of new rows"><input className="form-control" type="number" min="1" max="50" required value={bulkForm.rowCount} onChange={setBulkValue('rowCount', bulkForm, setBulkForm)} /></Field>
                      <Field label="Seats in each row"><input className="form-control" type="number" min="1" max="100" required value={bulkForm.seatsPerRow} onChange={setBulkValue('seatsPerRow', bulkForm, setBulkForm)} /></Field>
                      <Field label="Seats before an aisle"><input className="form-control" type="number" min="1" max="100" required value={bulkForm.seatsPerBlock} onChange={setBulkValue('seatsPerBlock', bulkForm, setBulkForm)} /><span className="form-text">The next group is separated by an aisle.</span></Field>
                      <Field label="Optional seat number prefix"><input className="form-control" maxLength="20" value={bulkForm.prefix} onChange={setBulkValue('prefix', bulkForm, setBulkForm)} placeholder="For example: HALL-" /></Field>
                      <div className="seat-bulk-preview">{previewBulk(bulkForm, data.seats)}</div>
                      <div className="form-actions"><button className="btn btn-primary" disabled={saving}>{saving ? 'Adding seats…' : `Add ${Number(bulkForm.rowCount) * Number(bulkForm.seatsPerRow)} seats to ${room.name}`}</button></div>
                    </form> : <form className="seat-bulk-form" onSubmit={createSeat}>
                      <Field label="Seat number"><input className="form-control" required maxLength="50" value={seatForm.seatNumber} onChange={setValue('seatNumber', seatForm, setSeatForm)} /></Field>
                      <details className="seat-layout-options">
                        <summary>Adjust its position in the visual map (optional)</summary>
                        <div className="seat-layout-fields">
                          <Field label="Row"><input className="form-control" maxLength="20" value={seatForm.rowLabel} onChange={setValue('rowLabel', seatForm, setSeatForm)} placeholder="A, B, C…" /></Field>
                          <Field label="Aisle block"><input className="form-control" type="number" min="1" value={seatForm.blockNumber} onChange={setValue('blockNumber', seatForm, setSeatForm)} /></Field>
                          <Field label="Position in block"><input className="form-control" type="number" min="1" value={seatForm.columnNumber} onChange={setValue('columnNumber', seatForm, setSeatForm)} /></Field>
                        </div>
                        <span className="form-text">Fill all three positions together, or leave them blank to add this seat as unplaced.</span>
                      </details>
                      <div className="form-actions"><button className="btn btn-primary" disabled={saving}>{saving ? 'Adding seat…' : `Add ${seatForm.seatNumber || 'seat'} to ${room.name}`}</button></div>
                    </form>}
                  </section>}

                  <div className="seat-map-controls panel">
                    <Field label="Search seat or candidate"><input className="form-control" value={seatQuery} onChange={(event) => setSeatQuery(event.target.value)} placeholder="Seat number, candidate name or registration" /></Field>
                    <Field label="Filter status"><select className="form-select" value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
                      <option value="">All statuses</option>
                      {['AVAILABLE', 'ASSIGNED', 'OCCUPIED', 'UNAVAILABLE'].map((status) => <option value={status} key={status}>{statusNames[status]}</option>)}
                    </select></Field>
                  </div>

                  {selectedSeat && <div ref={seatDetailsRef}>
                    <SeatDetails
                      seat={selectedSeat}
                      floor={floor}
                      room={room}
                      canManage={canManage}
                      canAllocate={canAllocate}
                      candidateQuery={candidateQuery}
                      setCandidateQuery={(value) => {
                        setCandidateQuery(value);
                        setCandidateSearchComplete(false);
                        setCandidateRows([]);
                        setCandidateId('');
                        setCandidateEligibility(null);
                        eligibilityRequest.current += 1;
                      }}
                      candidateRows={candidateRows}
                      candidateId={candidateId}
                      onCandidateChange={loadCandidateEligibility}
                      candidateEligibility={candidateEligibility}
                      eligibilityLoading={eligibilityLoading}
                      candidateSearchComplete={candidateSearchComplete}
                      onSearchCandidates={searchCandidates}
                      onAssign={assignSeat}
                      candidateSearching={candidateSearching}
                      allocating={allocating}
                      onRelease={releaseSeat}
                      onCheckIn={checkIn}
                      onCheckOut={checkOut}
                      onEdit={startEdit}
                      onStatus={changeSeatStatus}
                      editSeat={editSeat}
                      seatForm={seatForm}
                      setSeatForm={setSeatForm}
                      onSave={updateSeat}
                      saving={saving}
                    />
                  </div>}

                  <section className="visual-seat-map panel" aria-label={`${room.name} seat layout`} ref={seatMapRef}>
                    <div className="screen-indicator"><span>SCREEN / FRONT</span></div>
                    <p className="seat-map-help">
                      {canAllocate
                        ? 'Select a green available seat to assign it to a student. The assignment panel will open automatically.'
                        : 'Select a seat to view its current status and details.'}
                    </p>
                    {!data.seats.length && <EmptyState title="No seats in this room" message="Add individual seats or create a positioned layout in bulk." />}
                    {hasSeatFilter && matchingSeatIds.size === 0 && <p className="seat-filter-note">No seats match these filters. All seats remain visible in their layout positions.</p>}
                    {loading && <LoadingState label="Loading seats…" />}
                    {!loading && !data.seats.length && <EmptyState title="No seats in this room" message="Add seats to this room first." />}
                    {!loading && data.seats.length > 0 && <div className="seat-map-scroll">
                      {rows.map(([rowLabel, blocks]) => (
                        <div className="seat-map-row" key={rowLabel}>
                          <span className="seat-row-label">{rowLabel}</span>
                          <div className="seat-blocks">
                            {blocks.map(([blockNumber, seats]) => (
                              <div className="seat-block" key={`${rowLabel}-${blockNumber}`}>
                                {seats.map((seat) => (
                                  <button
                                    type="button"
                                    key={seat.id}
                                    title={seatTooltip(seat)}
                                    aria-label={seatTooltip(seat)}
                                    aria-pressed={seat.id === selectedSeatId}
                                    className={`visual-seat status-${seat.status.toLowerCase()}${seat.id === selectedSeatId ? ' selected' : ''}${hasSeatFilter ? matchingSeatIds.has(seat.id) ? ' filter-match' : ' filter-dimmed' : ''}`}
                                    onClick={() => selectSeat(seat)}
                                  >
                                    <span>{seat.seatNumber}</span>
                                  </button>
                                ))}
                              </div>
                            ))}
                          </div>
                        </div>
                      ))}
                    </div>}
                    {!loading && data.seats.some((seat) => !seat.rowLabel || !seat.blockNumber || !seat.columnNumber)
                      && <p className="seat-layout-note">Some existing seats have no saved row/block/column. Select one and add its layout position to place it accurately.</p>}
                  </section>

                </>
              )}
            </>
          )}
        </>
      )}
    </>
  );
}

function SeatDetails({
  seat, floor, room, canManage, canAllocate, candidateQuery, setCandidateQuery, candidateRows,
  candidateId, onCandidateChange, candidateEligibility, eligibilityLoading, onSearchCandidates,
  onAssign, candidateSearching, candidateSearchComplete, allocating, onRelease, onCheckOut,
  onCheckIn, onEdit, onStatus, editSeat, seatForm, setSeatForm, onSave, saving
}) {
  const selectedCandidate = candidateRows.find((candidate) => candidate.id === candidateId);
  const canConfirmAssignment = candidateEligibility?.status === 'ELIGIBLE' && !eligibilityLoading;
  return (
    <section className="panel seat-details-panel" aria-live="polite">
      <div className="seat-detail-heading">
        <div><span className="eyebrow">SELECTED SEAT</span><h2>{seat.seatNumber}</h2><p>{floor?.name} · {room?.name}</p></div>
        <SeatStatusBadge status={seat.status} />
      </div>
      {seat.status === 'ASSIGNED' || seat.status === 'OCCUPIED' ? (
        <div className="seat-candidate-details">
          <div><span>Candidate</span><strong>{seat.candidateName || 'Candidate record unavailable'}</strong></div>
          <div><span>Registration number</span><strong>{seat.candidateCode || '—'}</strong></div>
          <div><span>Allocation date</span><strong>{formatDate(seat.allocatedAt)}</strong></div>
          <div><span>Subscription</span><strong>{seat.subscriptionStatus || 'Not found'}</strong></div>
          <div><span>Subscription expiry</span><strong>{formatDate(seat.subscriptionExpiresAt)}</strong></div>
          {seat.status === 'OCCUPIED' && <>
            <div><span>Checked in</span><strong>{formatDate(seat.checkedInAt)}</strong></div>
            <div><span>Attendance</span><strong>{seat.attendanceStatus?.replaceAll('_', ' ') || 'CHECKED IN'}</strong></div>
          </>}
        </div>
      ) : <p className="muted-copy">{seat.description || (seat.status === 'AVAILABLE' ? 'This seat has no active allocation.' : 'This seat is unavailable.')}</p>}

      {seat.status === 'AVAILABLE' && canAllocate && <div className="seat-assign-controls">
        <h3>Assign this seat to a student</h3>
        <p>Search by student name or registration number, select the correct student, then confirm the assignment.</p>
        <div className="seat-candidate-search">
          <input
            className="form-control"
            value={candidateQuery}
            onChange={(event) => {
              setCandidateQuery(event.target.value);
            }}
            onKeyDown={(event) => { if (event.key === 'Enter') { event.preventDefault(); void onSearchCandidates(); } }}
            placeholder="Enter student name or registration number"
            aria-label="Search students by name or registration number"
          />
          <button type="button" className="btn btn-outline-primary" onClick={onSearchCandidates} disabled={!candidateQuery.trim() || candidateSearching}>
            {candidateSearching ? 'Searching…' : 'Find student'}
          </button>
        </div>
        {candidateRows.length === 0 && !candidateSearching && candidateQuery.trim() && !candidateSearchComplete
          && <p className="seat-search-hint">Enter a name or registration number, then select Find student.</p>}
        {candidateRows.length === 0 && !candidateSearching && candidateSearchComplete
          && <p className="seat-search-hint">No active students matched that search. Try another name or registration number.</p>}
        {candidateRows.length > 0 && <>
          <label className="form-label mt-3">Select student</label>
          <select className="form-select" value={candidateId} onChange={(event) => void onCandidateChange(event.target.value)}>
            <option value="">Choose a student</option>
            {candidateRows.map((candidate) => <option key={candidate.id} value={candidate.id}>{candidate.fullName} · {candidate.candidateId}</option>)}
          </select>
        </>}
        {selectedCandidate && <>
          <div className="assignment-candidate-summary">
            <h4>Candidate details</h4>
            <dl>
              <div><dt>Registration number</dt><dd>{selectedCandidate.candidateId}</dd></div>
              <div><dt>Name</dt><dd>{selectedCandidate.fullName}</dd></div>
              <div><dt>Phone</dt><dd>{selectedCandidate.phoneNumber || 'Not provided'}</dd></div>
              <div><dt>Email</dt><dd>{selectedCandidate.email || 'Not provided'}</dd></div>
              <div><dt>Subscription / trial</dt><dd>{eligibilityLoading
                ? 'Checking eligibility…'
                : candidateEligibility?.status === 'ELIGIBLE'
                  ? candidateEligibility.trial
                    && Date.parse(candidateEligibility.trial.expiresAt) > Date.now()
                    ? `Eligible trial · expires ${formatDate(candidateEligibility.trial.expiresAt)}`
                    : `${candidateEligibility.subscription?.status || 'Subscription'} · expires ${formatDate(candidateEligibility.subscription?.expiresAt)}`
                  : candidateEligibility?.status === 'ERROR'
                    ? 'Could not verify eligibility'
                    : 'No eligible active subscription or trial'}</dd></div>
              <div><dt>Assignment start date</dt><dd>{formatAttendanceDate(new Date())} · starts when confirmed</dd></div>
            </dl>
          </div>
          {eligibilityLoading && <p className="seat-search-hint">Checking current subscription and trial before enabling assignment…</p>}
          {candidateEligibility?.status === 'INELIGIBLE' && <p className="alert alert-warning mt-3 mb-0">
            This candidate is not currently eligible for a seat. An active trial or subscription (including the existing three-day grace period) is required.
          </p>}
          {candidateEligibility?.status === 'ERROR' && <p className="alert alert-danger mt-3 mb-0">
            Eligibility could not be verified. Please retry before assigning this seat.
          </p>}
          <button
            type="button"
            className="btn btn-primary mt-3"
            disabled={!canConfirmAssignment || allocating}
            onClick={onAssign}
          >
            {allocating ? 'Assigning…' : `Confirm assignment · ${seat.seatNumber}`}
          </button>
        </>}
      </div>}
      {seat.status === 'AVAILABLE' && !canAllocate && <p className="muted-copy">Your account can view seat availability but cannot assign seats. Contact a library administrator or receptionist.</p>}

      <div className="form-actions seat-detail-actions">
        {seat.status === 'ASSIGNED' && <button type="button" className="btn btn-primary" onClick={onCheckIn}>Check in candidate</button>}
        {seat.status === 'ASSIGNED' && <button type="button" className="btn btn-outline-danger" onClick={onRelease}>Release seat</button>}
        {seat.status === 'OCCUPIED' && <button type="button" className="btn btn-outline-primary" onClick={onCheckOut}>Check out candidate</button>}
        {canManage && !editSeat && <button type="button" className="btn btn-outline-primary" onClick={onEdit}>Edit seat / layout</button>}
        {canManage && !['ASSIGNED', 'OCCUPIED'].includes(seat.status) && seat.status !== 'MAINTENANCE'
          && <button type="button" className="btn btn-outline-secondary" onClick={() => onStatus(seat, 'MAINTENANCE')}>Mark maintenance</button>}
        {canManage && ['MAINTENANCE', 'INACTIVE'].includes(seat.status)
          && <button type="button" className="btn btn-outline-primary" onClick={() => onStatus(seat, 'AVAILABLE')}>Reactivate seat</button>}
      </div>

      {editSeat && <form className="seat-edit-form" onSubmit={onSave}>
        <SeatLayoutFields form={seatForm} setForm={setSeatForm} includeStatus={!['ASSIGNED', 'OCCUPIED'].includes(seat.status)} />
        <div className="form-actions">
          <button className="btn btn-primary" disabled={saving}>{saving ? 'Saving…' : 'Save seat'}</button>
        </div>
      </form>}
    </section>
  );
}

function SeatLayoutFields({ form, setForm, includeStatus = false }) {
  return <>
    <Field label="Seat number"><input className="form-control" required maxLength="50" value={form.seatNumber} onChange={setValue('seatNumber', form, setForm)} /></Field>
    <Field label="Seat type"><input className="form-control" required maxLength="50" value={form.seatType} onChange={setValue('seatType', form, setForm)} /></Field>
    <Field label="Row label"><input className="form-control" maxLength="20" value={form.rowLabel} onChange={setValue('rowLabel', form, setForm)} placeholder="A, B, C…" /></Field>
    <Field label="Aisle block"><input className="form-control" type="number" min="1" value={form.blockNumber} onChange={setValue('blockNumber', form, setForm)} /></Field>
    <Field label="Column in block"><input className="form-control" type="number" min="1" value={form.columnNumber} onChange={setValue('columnNumber', form, setForm)} /></Field>
    {includeStatus && <Field label="Seat availability"><select className="form-select" value={form.status || 'AVAILABLE'} onChange={setValue('status', form, setForm)}>
      {['AVAILABLE', 'MAINTENANCE', 'INACTIVE'].map((status) => <option key={status} value={status}>{statusNames[status]}</option>)}
    </select></Field>}
    <Field label="Description"><input className="form-control" maxLength="2000" value={form.description} onChange={setValue('description', form, setForm)} /></Field>
  </>;
}

function groupSeats(seats) {
  const rows = new Map();
  seats.forEach((seat) => {
    const rowLabel = seat.rowLabel || 'Unplaced';
    const blockNumber = seat.blockNumber || 1;
    if (!rows.has(rowLabel)) rows.set(rowLabel, new Map());
    const blocks = rows.get(rowLabel);
    if (!blocks.has(blockNumber)) blocks.set(blockNumber, []);
    blocks.get(blockNumber).push(seat);
  });
  return [...rows.entries()]
    .sort(([a], [b]) => a === 'Unplaced' ? 1 : b === 'Unplaced' ? -1 : a.localeCompare(b, undefined, { numeric: true }))
    .map(([label, blocks]) => [label, [...blocks.entries()]
      .sort(([a], [b]) => a - b)
      .map(([block, items]) => [block, items.sort((a, b) => {
        if (a.columnNumber && b.columnNumber && a.columnNumber !== b.columnNumber) return a.columnNumber - b.columnNumber;
        return a.seatNumber.localeCompare(b.seatNumber, undefined, { numeric: true });
      })])]);
}

function rowName(index) {
  let value = index + 1;
  let name = '';
  while (value > 0) {
    value -= 1;
    name = String.fromCharCode(65 + (value % 26)) + name;
    value = Math.floor(value / 26);
  }
  return name;
}

function occupancyPercent(room) {
  return room.totalSeats ? Math.round((room.occupiedSeats / room.totalSeats) * 100) : 0;
}

function seatTooltip(seat) {
  const status = statusNames[seat.status] || seat.status;
  return seat.candidateName
    ? `${seat.seatNumber} · ${status} · ${seat.candidateName} (${seat.candidateCode || 'no registration'})`
    : `${seat.seatNumber} · ${status}`;
}

function formatDate(value) {
  return formatAttendanceDateTime(value);
}

function previewBulk(form, existingSeats) {
  const rows = Math.max(1, Number(form.rowCount) || 1);
  const seats = Math.max(1, Number(form.seatsPerRow) || 1);
  const block = Math.max(1, Number(form.seatsPerBlock) || 1);
  const firstRow = nextRowIndex(existingSeats);
  return `Adds ${rows * seats} seats across ${rows} new rows · ${Math.ceil(seats / block)} seating block(s) per row · aisle after every ${block} seats. First seat: ${form.prefix}${rowName(firstRow)}01`;
}

function nextRowIndex(seats) {
  const existing = seats
    .map((seat) => rowIndex(seat.rowLabel))
    .filter((index) => index >= 0);
  return existing.length ? Math.max(...existing) + 1 : 0;
}

function rowIndex(label) {
  if (!label || !/^[a-z]+$/i.test(label)) return -1;
  return [...label.toUpperCase()].reduce((value, character) => value * 26 + character.charCodeAt(0) - 64, 0) - 1;
}

function SeatStat({ label, value, tone }) {
  return <div className={`seat-stat seat-stat-${tone}`}><span>{label}</span><strong>{value.toLocaleString()}</strong></div>;
}

function Legend({ color, label }) {
  return <span><i className={`legend-dot legend-${color}`} />{label}</span>;
}

function SeatStatusBadge({ status }) {
  return <span className={`seat-status-pill status-${status.toLowerCase()}`}>
    {statusNames[status] || status.replaceAll('_', ' ')}
  </span>;
}

function hasPartialPosition(form) {
  const values = [form.rowLabel, form.blockNumber, form.columnNumber].map((value) => String(value || '').trim());
  return values.some(Boolean) && !values.every(Boolean);
}

function setValue(key, form, setForm) {
  return (event) => setForm({ ...form, [key]: event.target.value });
}

function setBulkValue(key, form, setForm) {
  return (event) => setForm({ ...form, [key]: event.target.value });
}

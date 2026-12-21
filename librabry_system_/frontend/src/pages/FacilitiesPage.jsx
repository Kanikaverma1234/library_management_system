import { useCallback, useEffect, useState } from 'react';
import { AlertMessage, DataTable, Field, PageHeader, StatusBadge, useFeedback } from '../components/Feedback.jsx';
import { facilityApi } from '../services/api.js';
import { useAuth } from '../state/AuthContext.jsx';

const floorBlank = { floorNumber: 0, name: '', description: '' };
const roomBlank = { floorId: '', name: '', description: '' };

export default function FacilitiesPage() {
  const { libraryId } = useAuth();
  const [floors, setFloors] = useState([]);
  const [rooms, setRooms] = useState([]);
  const [floorForm, setFloorForm] = useState(floorBlank);
  const [roomForm, setRoomForm] = useState(roomBlank);
  const [editFloor, setEditFloor] = useState(null);
  const [editRoom, setEditRoom] = useState(null);
  const [loading, setLoading] = useState(true);
  const { feedback, setFeedback, run } = useFeedback();

  const load = useCallback(async () => {
    if (!libraryId) return;
    setLoading(true);
    const [floorList, roomList] = await Promise.all([
      run(() => facilityApi.floors(libraryId)),
      run(() => facilityApi.rooms(libraryId, { page: 0, size: 100 }))
    ]);
    if (floorList) setFloors(floorList);
    if (roomList) setRooms(roomList.items || []);
    setLoading(false);
  }, [libraryId]);
  useEffect(() => { load(); }, [load]);
  const activeFloors = floors.filter((floor) => floor.status === 'ACTIVE');

  const saveFloor = async (event) => {
    event.preventDefault();
    const payload = { ...floorForm, floorNumber: Number(floorForm.floorNumber) };
    const result = await run(() => editFloor
      ? facilityApi.updateFloor(libraryId, editFloor.id, payload)
      : facilityApi.createFloor(libraryId, payload), editFloor ? 'Floor updated.' : 'Floor created.');
    if (result) { setFloorForm(floorBlank); setEditFloor(null); await load(); }
  };
  const saveRoom = async (event) => {
    event.preventDefault();
    const payload = { ...roomForm };
    const result = await run(() => editRoom
      ? facilityApi.updateRoom(libraryId, editRoom.id, payload)
      : facilityApi.createRoom(libraryId, payload), editRoom ? 'Room updated.' : 'Room created.');
    if (result) {
      setRooms((current) => [result, ...current.filter((room) => room.id !== result.id)]);
      setRoomForm(roomBlank);
      setEditRoom(null);
      await load();
    }
  };
  const deactivateFloor = async (row) => {
    if (window.confirm(`Deactivate floor ${row.name}?`)) {
      const done = await run(() => facilityApi.deactivateFloor(libraryId, row.id), 'Floor deactivated.');
      if (done) await load();
    }
  };
  const deactivateRoom = async (row) => {
    if (window.confirm(`Deactivate room ${row.name}?`)) {
      const done = await run(() => facilityApi.deactivateRoom(libraryId, row.id), 'Room deactivated.');
      if (done) await load();
    }
  };
  const floorName = (id) => floors.find((floor) => floor.id === id)?.name || '—';

  return (
    <>
      <PageHeader title="Floors and rooms" description="Organize the spaces in your library." />
      <AlertMessage kind={feedback?.kind} onClose={() => setFeedback(null)}>{feedback?.message}</AlertMessage>
      <div className="panel mb-4">
        <h2>Floors</h2>
        <DataTable loading={loading} rows={floors} columns={[
          { key: 'floorNumber', label: 'Floor' }, { key: 'name', label: 'Name' }, { key: 'description', label: 'Description' },
          { key: 'status', label: 'Status', render: (row) => <StatusBadge value={row.status} /> },
          { key: 'actions', label: 'Actions', render: (row) => <div className="table-actions"><button className="btn btn-sm btn-outline-primary" onClick={() => { setEditFloor(row); setFloorForm({ floorNumber: row.floorNumber, name: row.name, description: row.description || '' }); }}>Edit</button><button className="btn btn-sm btn-outline-danger" onClick={() => deactivateFloor(row)}>Deactivate</button></div> }
        ]} />
      </div>
      <div className="panel mb-4">
        <h2>{editFloor ? 'Update floor' : 'Add a floor'}</h2>
        <form className="form-grid" onSubmit={saveFloor}>
          <Field label="Floor number"><input className="form-control" type="number" min="-20" required value={floorForm.floorNumber} onChange={(event) => setFloorForm({ ...floorForm, floorNumber: event.target.value })} /></Field>
          <Field label="Floor name"><input className="form-control" required maxLength="100" value={floorForm.name} onChange={setValue('name', floorForm, setFloorForm)} /></Field>
          <Field label="Description"><input className="form-control" maxLength="2000" value={floorForm.description} onChange={setValue('description', floorForm, setFloorForm)} /></Field>
          <div className="form-actions"><button className="btn btn-primary">{editFloor ? 'Save floor' : 'Add floor'}</button><button type="button" className="btn btn-outline-secondary" onClick={() => { setEditFloor(null); setFloorForm(floorBlank); }}>Clear</button></div>
        </form>
      </div>
      <div className="panel mb-4">
        <h2>Rooms</h2>
        <DataTable loading={loading} rows={rooms} columns={[
          { key: 'name', label: 'Room' }, { key: 'floorId', label: 'Floor', render: (row) => floorName(row.floorId) },
          { key: 'description', label: 'Description' }, { key: 'status', label: 'Status', render: (row) => <StatusBadge value={row.status} /> },
          { key: 'actions', label: 'Actions', render: (row) => <div className="table-actions"><button className="btn btn-sm btn-outline-primary" onClick={() => { setEditRoom(row); setRoomForm({ floorId: row.floorId || '', name: row.name, description: row.description || '' }); }}>Edit</button><button className="btn btn-sm btn-outline-danger" onClick={() => deactivateRoom(row)}>Deactivate</button></div> }
        ]} />
      </div>
      <div className="panel">
        <h2>{editRoom ? 'Update room' : 'Add a room'}</h2>
        {!loading && activeFloors.length === 0 && <div className="alert alert-info">
          Add an active floor before creating a room.
        </div>}
        <form className="form-grid" onSubmit={saveRoom}>
          <Field label="Floor"><select className="form-select" required disabled={!activeFloors.length} value={roomForm.floorId} onChange={setValue('floorId', roomForm, setRoomForm)}><option value="">Choose a floor</option>{activeFloors.map((floor) => <option value={floor.id} key={floor.id}>{floor.name} (Floor {floor.floorNumber})</option>)}</select></Field>
          <Field label="Room name"><input className="form-control" required maxLength="120" placeholder="e.g. Main Reading Hall" value={roomForm.name} onChange={setValue('name', roomForm, setRoomForm)} /><span className="form-text">Room names must be unique within the selected floor.</span></Field>
          <Field label="Description"><input className="form-control" maxLength="2000" placeholder="e.g. Quiet study area with 20 seats" value={roomForm.description} onChange={setValue('description', roomForm, setRoomForm)} /></Field>
          <div className="form-actions"><button className="btn btn-primary" disabled={!activeFloors.length}>{editRoom ? 'Save room' : 'Add room'}</button><button type="button" className="btn btn-outline-secondary" onClick={() => { setEditRoom(null); setRoomForm(roomBlank); }}>Clear</button></div>
        </form>
      </div>
    </>
  );
}

function setValue(key, form, setForm) {
  return (event) => setForm({ ...form, [key]: event.target.value });
}

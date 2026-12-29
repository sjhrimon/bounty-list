"""Checks the app's saved data after each step on the emulator."""
import json, sys, datetime as D
step = sys.argv[1]; d = json.load(open('/tmp/now.json'))
t = {x['name']: x for x in d['tasks']}; c = {x['code']: x for x in d['courses']}; todo = {x['name']: x for x in d['todos']}
def ok(v, extra=''): print(('PASS ' if v else 'FAIL ') + step, extra)
rahim = lambda: [p for p in d['people'] if p['name'].lower() == 'rahim']
if step == 'semester': ok(d.get('activeSemester') and c['CSE323']['credits'] == 3 and c['CSE323']['name'] == 'Operating Systems')
if step == 'added': ok('Lab report' in t and t['Lab report']['kind'] == 'Report' and t['Lab report'].get('course') == 3 and len(t['Lab report']['reminders']) == 4)
if step == 'note-needed': ok(len(t['OS assignment']['delays']) == 1, 'no delay without a note')
if step == 'delayed': a = t['OS assignment']; ok(len(a['delays']) == 2 and a['delays'][-1]['note'] == 'Was sick' and a['due'] > a['first'])
if step == 'quiz-done': ok(t['OS quiz 3']['state'] == 'DONE' and t['OS quiz 3']['markPending'])
if step == 'todo': ok('Call home' in todo and todo['Print project report'].get('doneAt'))
if step == 'mark': ok(c['CSE323']['parts'].get('Final', {}).get('v') == 20 and not t['OS quiz 3']['markPending'])
if step == 'routine': ok({s['day'] for s in c['CSE324']['slots']} >= {1, 4})
if step == 'money': ok(len(rahim()) == 1 and sum(e['poisha'] for e in rahim()[0]['entries']) == 34950, 'one Rahim account, Tk 349.50')
if step == 'missed': ok(str(D.date.today()) in c['CSE323']['missed'] and d.get('eveningDone') == str(D.date.today()))
if step == 'restored':
    b = json.load(open('/tmp/before.json')); s = lambda x: {k: v for k, v in x.items() if k not in ('lastLook', 'lastBackup', 'ringing')}
    ok('Buy a gift' in todo and s(b) == s(d), 'same as before the backup')
st = lambda n: t.get(n, {}).get('state')
if step == 'delete-cancelled': ok(st('Thesis draft') == 'OPEN', 'Cancel keeps it')
if step == 'one-deleted': ok(st('Thesis draft') == 'REMOVED' and st('OS lab report') == 'OPEN')
if step == 'day-kept': ok(st('OS lab report') == 'OPEN' and st('AI quiz') == 'OPEN', 'Cancel keeps the day')
if step == 'day-cleared': ok(st('OS lab report') == st('AI quiz') == 'REMOVED' and st('OS final') == st('Pay hall fee') == 'OPEN', 'other days stay')
if step == 'finished-cleared': ok(todo and not any(x.get('doneAt') for x in todo.values()))
if step == 'todos-kept': ok(len(todo) > 0, 'Cancel keeps them')
if step == 'todos-cleared': ok(not todo)
if step == 'person-deleted': ok([p['name'] for p in d['people']] == ['Rahim'])
if step == 'entry-deleted': ok(sum(e['poisha'] for e in rahim()[0]['entries']) == 50000 and len(rahim()[0]['entries']) == 3)
if step == 'put-back': ok(st('Thesis draft') == 'OPEN')
if step == 'erased': ok('OS lab report' not in t and 'AI quiz' in t)
if step == 'history-cleared': ok(all(x['state'] == 'OPEN' for x in d['tasks']) and st('OS final') == 'OPEN')
if step == 'board-done': ok(t['Prepare AI presentation']['state'] == 'DONE')
if step == 'test-gone': ok('Test alarm' not in t, 'the test leaves nothing behind')
if step == 'soon':
    at = (D.datetime.now() + D.timedelta(seconds=130)).replace(microsecond=0)
    d['tasks'] = [dict(t['Project report'], name='Reminder after restart', due=at.isoformat(), first=at.isoformat(), origin=at.isoformat(), reminders=[0], since=(at - D.timedelta(minutes=10)).isoformat())]
    print('due at', at); json.dump(d, open('/tmp/soon.json', 'w'))

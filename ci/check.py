"""Checks the app's saved data after each step on the emulator."""
import json, sys, datetime as D
step = sys.argv[1]; d = json.load(open('/tmp/now.json'))
t = {x['name']: x for x in d['tasks']}
def ok(c, extra=''): print(('PASS ' if c else 'FAIL ') + step, extra)
if step == 'added': ok('Lab report' in t and t['Lab report']['kind'] == 'Report' and t['Lab report'].get('course') == 3 and len(t['Lab report']['reminders']) == 4)
if step == 'note-needed': ok(len(t['OS assignment']['delays']) == 1, 'no delay without a note')
if step == 'delayed': a = t['OS assignment']; ok(len(a['delays']) == 2 and a['delays'][-1]['note'] == 'Was sick' and a['due'] > a['first'])
if step == 'quiz-done': ok(t['OS quiz 3']['state'] == 'DONE' and t['OS quiz 3']['markPending'])
if step in ('money', 'restart'):
    r = [p for p in d['people'] if p['name'].lower() == 'rahim']; ok(len(r) == 1 and sum(e['poisha'] for e in r[0]['entries']) == 34950 and len(t) >= 8, 'one Rahim account, Tk 349.50')
if step == 'soon':
    at = (D.datetime.now() + D.timedelta(seconds=130)).replace(microsecond=0); since = (at - D.timedelta(minutes=10)).isoformat()
    d['tasks'] = [dict(t['Lab report'], name='Reminder after restart', due=at.isoformat(), first=at.isoformat(), reminders=[0], since=since)]
    json.dump(d, open('/tmp/soon.json', 'w'))

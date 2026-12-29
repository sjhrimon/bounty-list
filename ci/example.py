"""Example data for the emulator pictures. Invented, nobody's real marks or money."""
import json, datetime as D
n = D.datetime.now().replace(second=0, microsecond=0); t = n.date(); f = lambda x: x.strftime('%Y-%m-%dT%H:%M')
d = lambda k, h, m=0: D.datetime.combine(t + D.timedelta(k), D.time(h, m)); wd = t.isoweekday()
i = [100]
def nid(): i[0] += 1; return i[0]
def task(name, kind, due, high=False, course=None, delays=()): return dict(id=nid(), name=name, kind=kind, course=course, first=f(due), due=f(due), reminders=[60, 0], repeat='YEARLY' if kind == 'Birthday' else 'NEVER', high=high, details='', since=f(n), delays=list(delays), state='OPEN', closeNote='', markPending=False)
def mk(v, g=False): return dict(v=v, g=g)
def course(id, code, name, cr, lab, slots, q, parts, missed=()): return dict(id=id, semester=1, code=code, name=name, credits=cr, lab=lab, slots=slots, missed=list(missed), quizzes=q, quizCount=0, parts=parts)
s = lambda day, a, b: dict(day=day, start=a, end=b)
data = dict(app='bounty-list', version=1, nextId=500, activeSemester=1, eveningMin=1260, goal=3.0, lock=False, lastLook=f(n), setupSeen=True, ringing=[],
  tasks=[task('Thesis update to supervisor', 'Thesis', d(0, 23, 50), True), task('OS assignment', 'Assignment', d(-1, 10), course=2, delays=[dict(on=f(d(-3, 9)), **{'from': f(d(-3, 10))}, to=f(d(-1, 10)), reason='Deadline changed', note='Sir moved it')]),
    task('Prepare AI presentation', 'Presentation', d(0, 23, 55), course=1), task('Nadia', 'Birthday', d(1, 9)), task('OS quiz 3', 'Quiz', d(1, 10), course=2), task('Pay hall fee', 'Personal', d(1, 12)), task('AI assignment', 'Assignment', d(1, 15), course=1), task('Viva slides', 'Presentation', d(1, 17)), task('Thesis draft', 'Thesis', d(2, 12)), task('OS lab report', 'Report', d(2, 14), course=3), task('AI quiz', 'Quiz', d(2, 16), course=1), task('OS final', 'Final', d(4, 10), True, 2), task('Project report', 'Report', d(12, 12))],
  todos=[dict(id=nid(), name='Print project report'), dict(id=nid(), name='Buy a gift'), dict(id=nid(), name='Email lab report', doneAt=f(n))],
  semesters=[dict(id=1, name='Fall 2026')],
  courses=[course(1, 'CSE316', 'Artificial Intelligence', 3, False, [s(wd, 510, 600)], [mk(8), mk(9), None], {'Attendance': mk(5), 'Mid': mk(17), 'Assignment': mk(4, True)}),
    course(2, 'CSE323', 'Operating Systems', 3, False, [s(wd, 690, 780)], [mk(9), mk(10), mk(11)], {'Attendance': mk(6), 'Mid': mk(16), 'Assignment': mk(4, True), 'Presentation': mk(6, True)}, [str(t - D.timedelta(7))]),
    course(3, 'CSE324', 'Operating Systems Lab', 1.5, True, [s(wd % 7 + 1, 870, 990)], [None]*3, {'Total': mk(65, True)})],
  people=[dict(name='Rahim', entries=[dict(id=nid(), date=str(t - D.timedelta(17)), poisha=60000, note='Lent for bus tickets'), dict(id=nid(), date=str(t - D.timedelta(9)), poisha=-30000, note='He paid back some'), dict(id=nid(), date=str(t), poisha=20000, note='Lunch, I paid for him')]), dict(name='Karim', entries=[dict(id=nid(), date=str(t), poisha=-25000, note='Books')])],
  log=[])
print(json.dumps(data))

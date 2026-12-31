// An evening with eight people at the table, all of them doing things at the same time. It fails when Taverna is slow.
//
//   k6 run -e TAVERNA=http://localhost:8195 load/evening.js
//
// It makes accounts and a campaign, so it only wants a Taverna where nobody has been yet. docs/performance.md says how to
// open one just for this.
import http from 'k6/http';
import { sleep } from 'k6';
import exec from 'k6/execution';
import { Counter, Trend } from 'k6/metrics';
import { WebSocket } from 'k6/websockets';

const TAVERNA = __ENV.TAVERNA || 'http://localhost:8195';
const PEOPLE = Number(__ENV.PEOPLE || 8);
const SECONDS = Number(__ENV.SECONDS || 90);
const API = `${TAVERNA}/api/v1`;
const MAP = open('map.png', 'b');
const SMALL = open('small.png', 'b');
const PASSWORD = 'solo para probar esta noche';
/** Java gets faster while it works, and in an evening nobody notices the first seconds. */
const WARM_UP = 30;

/** From what somebody does until the server says that it is done, with everybody already told. */
const answer = new Trend('answer', true);
const cold = new Trend('answer_at_the_beginning', true);
const refused = new Counter('refused');
const cuts = new Counter('cuts');
const heard = new Counter('heard');

export const options = {
  scenarios: {
    evening: { executor: 'per-vu-iterations', vus: PEOPLE, iterations: 1, maxDuration: `${SECONDS + 60}s` },
  },
  thresholds: {
    'http_req_duration{part:evening}': ['p(95)<250', 'p(99)<600'],
    'http_req_failed{part:evening}': ['rate<0.01'],
    answer: ['p(95)<200', 'p(99)<400'],
    refused: ['count<1'],
    cuts: ['count<1'],
  },
  summaryTrendStats: ['avg', 'med', 'p(95)', 'p(99)', 'max'],
};

/** What the browser of somebody keeps. */
class Browser {
  constructor(cookies = {}) {
    this.jar = new http.CookieJar();
    Object.entries(cookies).forEach(([name, value]) => this.jar.set(TAVERNA, name, value));
  }

  cookies() {
    const all = this.jar.cookiesForURL(TAVERNA);
    return Object.fromEntries(Object.entries(all).map(([name, [value]]) => [name, value]));
  }

  get(path) {
    return this.ask('GET', path);
  }

  post(path, body) {
    return this.ask('POST', path, JSON.stringify(body), { 'Content-Type': 'application/json' });
  }

  put(path, body) {
    return this.ask('PUT', path, JSON.stringify(body), { 'Content-Type': 'application/json' });
  }

  ask(method, path, body = null, headers = {}) {
    if (method !== 'GET' && !this.cookies()['XSRF-TOKEN']) {
      this.get('/session');
    }
    const token = method === 'GET' ? {} : { 'X-XSRF-TOKEN': this.cookies()['XSRF-TOKEN'] };
    // The addresses have identifiers, and each one would be counted as another place.
    const name = `${method} ${path.replace(/[0-9a-f-]{36}/g, '*').replace(/\?.*/, '')}`;
    const tags = { name, part: exec.vu.idInTest ? 'evening' : 'before' };
    return http.request(method, `${API}${path}`, body, { jar: this.jar, headers: { ...headers, ...token }, tags });
  }
}

function must(answer, what) {
  if (answer.status >= 300) {
    exec.test.abort(`${what}: ${answer.status} ${answer.body}`);
  }
  return answer.body ? answer.json() : undefined;
}

function newcomer(name, invitation) {
  const browser = new Browser();
  const email = `${name.toLowerCase()}@example.com`;
  const { secret } = must(browser.post('/sign-ups', { email, invitation }), `${name} asks for an account`);
  const { id } = must(
    browser.post('/accounts', { secret, invitation, name, password: PASSWORD }),
    `${name} makes an account`,
  );
  return { id, name, browser };
}

export function setup() {
  if (!must(new Browser().get('/session'), 'Is anybody there?').firstAccount) {
    exec.test.abort('Somebody has already been in this Taverna. It has to be a new one, and never the real one.');
  }
  const dm = newcomer('Nerea');
  const { id: campaign } = must(
    dm.browser.post('/campaigns', { name: 'La noche de carga', description: '' }),
    'A campaign',
  );
  const { link } = must(
    dm.browser.post(`/campaigns/${campaign}/invitation`, { days: 1, people: PEOPLE }),
    'An invitation',
  );
  const invitation = link.split('#')[1];
  const people = [dm];
  for (let i = 1; i < PEOPLE; i++) {
    const player = newcomer(`Jugador${i}`, invitation);
    must(player.browser.post('/invitations/acceptance', { invitation }), `${player.name} joins`);
    people.push(player);
  }
  const grid = { kind: 'SQUARE', size: 80, x: 0, y: 0, visible: true, metres: 1.5 };
  const { id: map } = must(
    dm.browser.ask('POST', `/campaigns/${campaign}/maps`, {
      image: http.file(MAP, 'map.png', 'image/png'),
      small: http.file(SMALL, 'small.png', 'image/png'),
      map: http.file(JSON.stringify({ name: 'El muelle', grid }), 'map.json', 'application/json'),
    }),
    'A map',
  );
  must(dm.browser.put(`/campaigns/${campaign}/table/map`, { map }), 'The map on the table');
  for (let i = 0; i < 30; i++) {
    const page = { id: crypto.randomUUID(), kind: 'SCENE', title: `Escena ${i}` };
    must(dm.browser.post(`/campaigns/${campaign}/pages`, page), 'A page');
  }
  return {
    campaign,
    map,
    people: people.map(({ id, name, browser }) => ({
      ...{ id, name, token: crypto.randomUUID(), monster: crypto.randomUUID() },
      cookies: browser.cookies(),
    })),
  };
}

/** The connection of somebody who is playing. */
class Table {
  constructor({ campaign, map }, { name, cookies, token }) {
    this.waiting = new Map();
    this.token = token;
    this.hasToken = false;
    this.began = Date.now();
    this.campaign = campaign;
    this.map = `/app/campaigns/${campaign}/maps/${map}`;
    this.isOver = false;
    this.inside = new Promise((ready) => (this.ready = ready));
    const cookie = Object.entries(cookies).map((it) => it.join('=')).join('; ');
    this.socket = new WebSocket(`${TAVERNA.replace('http', 'ws')}/api/v1/live`, null, {
      headers: { Cookie: cookie, Origin: TAVERNA },
    });
    this.socket.onopen = () =>
      this.write('CONNECT', {
        ...{ 'accept-version': '1.2', 'heart-beat': '3000,3000' },
        'X-XSRF-TOKEN': cookies['XSRF-TOKEN'],
      });
    this.socket.onmessage = ({ data }) => this.hear(data);
    this.socket.onclose = () => {
      clearInterval(this.beat);
      if (!this.isOver) {
        cuts.add(1);
        console.error(`${name} has lost the connection`);
      }
    };
    this.socket.onerror = ({ error }) => console.error(`${name}: ${error}`);
  }

  write(command, headers = {}, body = '') {
    const lines = Object.entries(headers).map((it) => it.join(':'));
    this.socket.send([command, ...lines, '', `${body}\0`].join('\n'));
  }

  hear(text) {
    if (text.startsWith('CONNECTED')) {
      this.beat = setInterval(() => this.socket.send('\n'), 2500);
      this.write('SUBSCRIBE', { id: 0, destination: '/user/queue/answers' });
      this.write('SUBSCRIBE', { id: 1, destination: '/user/queue/news' });
      this.send(`/app/campaigns/${this.campaign}/enter`, {}).then(this.ready);
    } else if (text.startsWith('MESSAGE')) {
      this.hasToken ||= text.includes(this.token);
      const message = JSON.parse(text.slice(text.indexOf('\n\n') + 2, text.lastIndexOf('\0')));
      if (message.command) {
        this.waiting.get(message.command)?.(message);
        this.waiting.delete(message.command);
      } else {
        heard.add(1);
      }
    } else if (text.startsWith('ERROR')) {
      console.error(text);
    }
  }

  /** Waits until it is done. */
  send(destination, body) {
    const id = crypto.randomUUID();
    const asked = Date.now();
    const done = new Promise((ready) =>
      this.waiting.set(id, (message) => {
        (asked - this.began < WARM_UP * 1000 ? cold : answer).add(Date.now() - asked);
        if (!message.done) {
          refused.add(1);
          console.error(`${body.type} was refused: ${message.reason ?? message.code}`);
        }
        ready();
      }),
    );
    this.write('SEND', { destination, 'command-id': id, 'content-type': 'application/json' }, JSON.stringify(body));
    return done;
  }

  do(type, body) {
    return this.send(this.map, { type, ...body });
  }

  /** Nobody answers this one, because only the last place matters. */
  tell(type, body) {
    const text = JSON.stringify({ type, ...body });
    this.write('SEND', { destination: this.map, 'content-type': 'application/json' }, text);
  }

  leave() {
    this.isOver = true;
    clearInterval(this.beat);
    this.socket.close();
  }
}

const wait = (milliseconds) => new Promise((done) => setTimeout(done, milliseconds));
const somewhere = (most) => 100 + Math.random() * (most - 200);

function figure(id, name, owner) {
  return { id, name, size: 1, fallen: false, states: [], ...(owner && { owner }) };
}

export default async function (data) {
  const me = data.people[exec.vu.idInTest - 1];
  const isDm = exec.vu.idInTest === 1;
  const browser = new Browser(me.cookies);
  const campaign = `/campaigns/${data.campaign}`;
  const table = new Table(data, me);
  await table.inside;
  if (isDm) {
    for (const { id, name, token, monster } of data.people) {
      const place = () => ({ x: somewhere(2400), y: somewhere(1600), rotation: 0, hidden: false });
      if (id !== me.id) {
        await table.do('PUT_TOKEN', { id: token, creature: figure(token, name, id), ...place() });
      }
      await table.do('PUT_TOKEN', { id: monster, creature: figure(monster, 'Trasgo'), ...place() });
    }
  }
  while (!isDm && !table.hasToken) {
    await wait(50);
  }
  const end = Date.now() + SECONDS * 1000;
  for (let turn = 0; Date.now() < end; turn++) {
    // The DM has all the monsters, and each player their own character.
    const token = isDm ? data.people[turn % PEOPLE].monster : me.token;
    await table.do('TAKE_TOKEN', { token });
    let [x, y] = [somewhere(2400), somewhere(1600)];
    for (let step = 0; step < 15; step++) {
      [x, y] = [x + 4, y + 3];
      table.tell('CARRY_TOKEN', { token, x, y });
      await wait(50);
    }
    await table.do('MOVE_TOKEN', { token, x, y, version: 0 });
    if (turn % 2 === 0) {
      browser.post(`${campaign}/rolls`, { id: crypto.randomUUID(), formula: '2d6+3', secret: false });
    }
    if (turn % 4 === 0) {
      ['story', 'heroes', 'notes', 'ties', `maps/${data.map}`, 'rolls'].forEach((page) =>
        browser.get(`${campaign}/${page}`),
      );
    }
    await wait(400 + Math.random() * 800);
  }
  table.leave();
}

export function teardown() {
  // The last seconds of what the server has to say, such as that people have gone.
  sleep(1);
}

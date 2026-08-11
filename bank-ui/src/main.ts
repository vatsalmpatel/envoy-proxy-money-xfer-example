import './style.css';
import { getAccounts, getTransactions, transfer, getLastServedBy } from './api';
import type { Account } from './types';

const app = document.querySelector<HTMLDivElement>('#app')!;
let accounts: Account[] = [];

const money = (n: number, ccy: string) =>
  new Intl.NumberFormat('en-US', { style: 'currency', currency: ccy }).format(n);

const options = () =>
  accounts.map(a => `<option value="${a.id}">${a.ownerName} (${a.id})</option>`).join('');

async function load() {
  accounts = await getAccounts();
}

function draw(message = '') {
  app.innerHTML = `
    <header>
      <h1>Demo Bank</h1>
      <span class="served">served by ${getLastServedBy()}</span>
    </header>

    <section class="accounts">
      ${accounts.map(a => `
        <button class="card" data-id="${a.id}">
          <div class="owner">${a.ownerName}</div>
          <div class="type">${a.type}</div>
          <div class="balance">${money(a.balance, a.currency)}</div>
        </button>`).join('')}
    </section>

    <section class="transfer">
      <h2>Transfer</h2>
      <div class="row">
        <select id="from">${options()}</select>
        <span class="arrow">→</span>
        <select id="to">${options()}</select>
        <input id="amount" type="number" step="0.01" min="0" placeholder="0.00" />
        <button id="send">Send</button>
      </div>
      ${message ? `<p class="msg">${message}</p>` : ''}
    </section>

    <section id="tx"></section>
  `;
  wire();
}

function wire() {
  app.querySelectorAll<HTMLButtonElement>('.card').forEach(btn =>
    btn.addEventListener('click', () => showTransactions(btn.dataset.id!)));
  app.querySelector<HTMLButtonElement>('#send')!.addEventListener('click', doTransfer);
}

async function showTransactions(id: string) {
  const acc = accounts.find(a => a.id === id)!;
  const txns = await getTransactions(id);
  app.querySelector<HTMLElement>('#tx')!.innerHTML = `
    <h2>Transactions — ${acc.ownerName}</h2>
    ${txns.length === 0 ? '<p>No transactions yet.</p>' : `
      <ul class="txns">${txns.map(t => `
        <li class="${t.type.toLowerCase()}">
          <span class="tag">${t.type}</span>
          <span>${money(t.amount, acc.currency)}</span>
          <span>${t.description}</span>
          <span class="when">${new Date(t.timestamp).toLocaleString()}</span>
        </li>`).join('')}
      </ul>`}
  `;
}

async function doTransfer() {
  const from = app.querySelector<HTMLSelectElement>('#from')!.value;
  const to = app.querySelector<HTMLSelectElement>('#to')!.value;
  const amount = parseFloat(app.querySelector<HTMLInputElement>('#amount')!.value);

  if (from === to) return draw('Choose two different accounts.');
  if (!amount || amount <= 0) return draw('Enter a positive amount.');

  try {
    await transfer(from, to, amount);
    await load();
    draw(`Transferred ${money(amount, 'USD')} from ${from} to ${to}.`);
  } catch (e) {
    draw((e as Error).message);
  }
}

load().then(() => draw());
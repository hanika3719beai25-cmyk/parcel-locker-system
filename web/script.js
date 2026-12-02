// Talks to the Java server using fetch

// makes text safe to show inside HTML
function esc(text) {
  if (text === null || text === undefined) {
    return "";
  }
  return String(text)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;");
}

function showMessage(text, isError) {
  const box = document.getElementById("message");
  box.innerHTML = '<div class="' + (isError ? "error" : "ok") + '">' + esc(text) + "</div>";
}

async function getData(url) {
  const response = await fetch(url);
  return await response.json();
}

// sends a form to the server
async function sendForm(url, form) {
  const response = await fetch(url, {
    method: "POST",
    body: new URLSearchParams(new FormData(form))
  });
  const data = await response.json();
  if (!response.ok) {
    throw new Error(data.error);
  }
  return data;
}

function sizeText(size) {
  return '<span class="' + size.toLowerCase() + '">' + esc(size) + "</span>";
}

// ---------- show the tables ----------

function showLockers(lockers, parcels) {
  let html = "<tr><th>Locker</th><th>Size</th><th>Status</th><th>Parcel inside</th></tr>";

  for (const locker of lockers) {
    let parcelId = "-";
    for (const parcel of parcels) {
      if (parcel.locker === locker.id && parcel.status === "stored") {
        parcelId = parcel.id;
      }
    }
    const status = locker.available
      ? '<span class="free">Free</span>'
      : '<span class="occupied">Occupied</span>';

    html += "<tr><td>" + esc(locker.id) + "</td><td>" + sizeText(locker.size) + "</td><td>"
      + status + "</td><td>" + esc(parcelId) + "</td></tr>";
  }
  document.getElementById("lockerTable").innerHTML = html;
}

function showParcels(parcels) {
  if (parcels.length === 0) {
    document.getElementById("parcelTable").innerHTML = "<tr><td>No parcels yet.</td></tr>";
    return;
  }

  let html = "<tr><th>Parcel</th><th>Recipient</th><th>Phone</th><th>Size</th>"
    + "<th>Arrived</th><th>Locker</th><th>Pickup code</th><th>Status</th></tr>";

  for (const p of parcels) {
    html += "<tr" + (p.overdue ? ' class="overdue"' : "") + ">"
      + "<td>" + esc(p.id) + "</td><td>" + esc(p.name) + "</td><td>" + esc(p.phone) + "</td>"
      + "<td>" + sizeText(p.size) + "</td><td>" + esc(p.arrival) + "</td>"
      + "<td>" + esc(p.locker || "-") + "</td><td>" + esc(p.code || "-") + "</td>"
      + "<td>" + esc(p.overdue ? "overdue" : p.status) + "</td></tr>";
  }
  document.getElementById("parcelTable").innerHTML = html;
}

function parcelList(title, list, emptyText) {
  let html = '<div class="report-block"><h3>' + title + " (" + list.length + ")</h3>";
  if (list.length === 0) {
    return html + "<p>" + emptyText + "</p></div>";
  }
  html += "<table><tr><th>Parcel</th><th>Recipient</th><th>Locker</th><th>Arrived</th></tr>";
  for (const p of list) {
    html += "<tr><td>" + esc(p.id) + "</td><td>" + esc(p.name) + "</td><td>"
      + esc(p.locker) + "</td><td>" + esc(p.arrival) + "</td></tr>";
  }
  return html + "</table></div>";
}

function showReports(r) {
  let html = '<div class="report-block"><h3>Occupied lockers (' + r.occupied.length + ")</h3>";
  if (r.occupied.length === 0) {
    html += "<p>No lockers are occupied.</p>";
  } else {
    html += "<p>" + r.occupied.map(l => esc(l.id) + " (" + esc(l.size) + ")").join(", ") + "</p>";
  }
  html += "</div>";

  html += parcelList("Pending collection", r.pending, "No parcels are waiting for collection.");
  html += parcelList("Overdue parcels (more than 24 hours)", r.overdue, "No parcels are overdue.");

  html += '<div class="report-block"><h3>Locker utilization</h3><p>'
    + r.occupiedCount + " of " + r.totalCount + " lockers in use = " + r.utilization + "%. "
    + r.waiting + " parcel(s) waiting for a locker.</p></div>";

  document.getElementById("reports").innerHTML = html;
}

// reload everything from the server
async function loadAll() {
  const lockers = await getData("/api/lockers");
  const parcels = await getData("/api/parcels");
  const reports = await getData("/api/reports");

  showLockers(lockers, parcels);
  showParcels(parcels);
  showReports(reports);
}

// ---------- forms ----------

function setupForm(formId, url, doneText) {
  const form = document.getElementById(formId);

  form.addEventListener("submit", async function (event) {
    event.preventDefault();
    try {
      const result = await sendForm(url, form);
      showMessage(doneText || result.message, false);
      form.reset();
      loadAll();
    } catch (error) {
      showMessage(error.message, true);
    }
  });
}

setupForm("lockerForm", "/api/lockers");
setupForm("parcelForm", "/api/parcels");
setupForm("collectForm", "/api/collect");

loadAll();

$(function () {
    const API = '/api/v1';
    const REFRESH_MS = 10000;

    let timer = null;
    let pending = 0;
    let lastUpdate = null;
    let stations = {};

    // ---------- Antworten lesen (JSON oder XML) ----------

    function convertText(t) {
        if (t === 'true') return true;
        if (t === 'false') return false;
        if (/^-?\d+(\.\d+)?$/.test(t)) return Number(t);
        return t;
    }

    function xmlToValue(el) {
        const children = Array.from(el.children);
        if (el.localName === 'List') {
            return children.map(xmlToValue);
        }
        if (children.length === 0) {
            return convertText(el.textContent);
        }
        if (children.every(function (c) { return c.localName === 'item'; })) {
            return children.map(xmlToValue);
        }
        const obj = {};
        children.forEach(function (c) { obj[c.localName] = xmlToValue(c); });
        return obj;
    }

    function parseBody(text) {
        const t = text.trim();
        if (t.startsWith('<')) {
            return xmlToValue($.parseXML(t).documentElement);
        }
        return JSON.parse(t);
    }

    function toErrorMessage(xhr) {
        if (xhr.status === 0) {
            return 'Server nicht erreichbar. Läuft die Anwendung?';
        }
        try {
            const body = parseBody(xhr.responseText);
            if (body && body.message) {
                return body.status + ' ' + body.error + ': ' + body.message;
            }
        } catch (e) { /* Body nicht lesbar, Fallback unten */ }
        return 'Fehler ' + xhr.status + ': ' + xhr.statusText;
    }

    // ---------- Hilfsfunktionen ----------

    function cleanParams(obj) {
        const result = {};
        Object.keys(obj || {}).forEach(function (k) {
            if (obj[k] !== undefined && obj[k] !== null && obj[k] !== '') {
                result[k] = obj[k];
            }
        });
        return result;
    }

    function updateStatus() {
        const $s = $('#status');
        if (pending > 0) {
            $s.addClass('loading').text('Lade Daten …');
        } else if (lastUpdate) {
            $s.removeClass('loading').text('Aktualisiert: ' + lastUpdate.toLocaleTimeString('de-AT'));
        }
    }

    function showError(msg) {
        const text = typeof msg === 'string' ? msg : 'Die Antwort des Servers konnte nicht gelesen werden.';
        $('#error').text(text).show();
    }

    function clearError() {
        $('#error').hide().text('');
    }

    function fmt(n, digits) {
        if (typeof n !== 'number') return String(n);
        return n.toLocaleString('de-AT', { maximumFractionDigits: digits === undefined ? 1 : digits });
    }

    function fmtTime(iso) {
        return new Date(iso).toLocaleString('de-AT');
    }

    function badge(level) {
        return $('<span class="badge">').addClass(String(level).toLowerCase()).text(level);
    }

    function toIso(localValue) {
        if (!localValue) return '';
        return new Date(localValue).toISOString().replace(/\.\d{3}Z$/, 'Z');
    }

    function api(path, params) {
        pending++;
        updateStatus();
        return $.ajax({
            url: API + path,
            method: 'GET',
            data: cleanParams(params),
            headers: { 'Accept': $('#format').val() },
            dataType: 'text'
        }).then(
            function (text) {
                lastUpdate = new Date();
                return parseBody(text);
            },
            function (xhr) {
                return $.Deferred().reject(toErrorMessage(xhr)).promise();
            }
        ).always(function () {
            pending--;
            updateStatus();
        });
    }

    // ---------- Anzeigen ----------

    function tile(label, value) {
        const $value = $('<div class="value">');
        if (typeof value === 'string') {
            $value.text(value);
        } else {
            $value.append(value);
        }
        return $('<div class="tile">')
            .append($value)
            .append($('<div class="label">').text(label));
    }

    function renderStations(list) {
        const previous = $('#station').val();
        const $select = $('#station').empty();
        stations = {};
        list.forEach(function (s) {
            stations[s.id] = s;
            $('<option>').val(s.id).text(s.id + ' - ' + s.name + ' (' + s.river + ')').appendTo($select);
        });
        if (previous && stations[previous]) {
            $select.val(previous);
        }
    }

    function renderCurrent(m) {
        $('#current').empty()
            .append(tile('Wasserstand', fmt(m.waterLevel) + ' cm'))
            .append(tile('Durchfluss', fmt(m.flowRate) + ' m³/s'))
            .append(tile('Niederschlag', fmt(m.rainfall) + ' mm/h'))
            .append(tile('Temperatur', fmt(m.temperature) + ' °C'))
            .append(tile('Akku', fmt(m.batteryLevel, 0) + ' %'))
            .append(tile('Status', m.status))
            .append(tile('Warnstufe', badge(m.warningLevel)))
            .append(tile('Zeitpunkt', fmtTime(m.timestamp)));
    }

    function renderAlerts(list) {
        const $ul = $('#alerts').empty();
        if (!list.length) {
            $ul.append($('<li class="muted">').text('Keine aktiven Warnungen'));
            return;
        }
        list.forEach(function (a) {
            $('<li>')
                .append(badge(a.warningLevel))
                .append($('<span>').text(a.stationId + ' - ' + a.stationName + ' (' + a.river + ')'))
                .append($('<span class="muted">').text(fmt(a.waterLevel) + ' cm, ' + fmtTime(a.timestamp)))
                .appendTo($ul);
        });
    }

    function renderHistory(list) {
        const $body = $('#history').empty();
        if (!list.length) {
            $body.append($('<tr>').append(
                $('<td colspan="8" class="muted">').text('Keine Messwerte im gewählten Bereich')));
            return;
        }
        list.forEach(function (m) {
            $('<tr>')
                .append($('<td>').text(m.stationId))
                .append($('<td>').text(fmtTime(m.timestamp)))
                .append($('<td>').text(fmt(m.waterLevel)))
                .append($('<td>').text(fmt(m.flowRate)))
                .append($('<td>').text(fmt(m.rainfall)))
                .append($('<td>').text(fmt(m.batteryLevel, 0)))
                .append($('<td>').text(m.status))
                .append($('<td>').append(badge(m.warningLevel)))
                .appendTo($body);
        });
    }

    // ---------- Daten laden ----------

    function loadStations() {
        api('/stations').done(function (list) {
            renderStations(list);
            refreshAll();
        }).fail(showError);
    }

    function loadCurrent() {
        const id = $('#station').val();
        if (!id) return;
        api('/stations/' + encodeURIComponent(id) + '/measurements/latest')
            .done(renderCurrent).fail(showError);
    }

    function loadHistory() {
        const id = $('#station').val();
        if (!id) return;
        api('/stations/' + encodeURIComponent(id) + '/measurements', {
            from: toIso($('#from').val()),
            to: toIso($('#to').val()),
            limit: $('#limit').val(),
            warningLevel: $('#warningLevel').val()
        }).done(renderHistory).fail(showError);
    }

    function loadAlerts() {
        api('/alerts').done(renderAlerts).fail(showError);
    }

    function refreshAll() {
        clearError();
        loadCurrent();
        loadHistory();
        loadAlerts();
    }

    function setupTimer() {
        clearInterval(timer);
        if ($('#autoRefresh').is(':checked')) {
            timer = setInterval(function () {
                if (pending === 0) refreshAll();
            }, REFRESH_MS);
        }
    }

    // ---------- Events ----------

    $('#format').on('change', loadStations);
    $('#station').on('change', refreshAll);
    $('#apply').on('click', function () { clearError(); loadHistory(); });
    $('#refresh').on('click', refreshAll);
    $('#autoRefresh').on('change', setupTimer);

    setupTimer();
    loadStations();
});
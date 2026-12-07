(function () {
    'use strict';

    const DEPORTES = {
        FUTBOL: { clase: 'deporte-futbol', acento: 'panel-acento-futbol', color: '#2F8F4E', fondo: '#E6F4EB', texto: '#FFFFFF', icono: 'bi-dribbble' },
        BASQUET: { clase: 'deporte-basquet', acento: 'panel-acento-basquet', color: '#E08A1E', fondo: '#FDF1E2', texto: '#2A1700', icono: 'bi-dribbble' },
        VOLEY: { clase: 'deporte-voley', acento: 'panel-acento-voley', color: '#2B6CB0', fondo: '#E6EFFA', texto: '#FFFFFF', icono: 'bi-circle-half' },
        FRONTON: { clase: 'deporte-fronton', acento: 'panel-acento-fronton', color: '#14808C', fondo: '#E3F3F5', texto: '#FFFFFF', icono: 'bi-square-half' },
        PING_PONG: { clase: 'deporte-pingpong', acento: 'panel-acento-pingpong', color: '#5B5FC7', fondo: '#ECECFB', texto: '#FFFFFF', icono: 'bi-record-circle' }
    };

    function obtenerIniciales(nombre) {
        if (!nombre) return 'US';
        const limpio = nombre.replace(',', ' ').trim();
        const partes = limpio.split(/\s+/).filter(Boolean);
        if (partes.length === 0) return 'US';
        if (partes.length === 1) return partes[0].slice(0, 2).toUpperCase();
        return (partes[0][0] + partes[partes.length - 1][0]).toUpperCase();
    }

    function initAvatares() {
        document.querySelectorAll('[data-avatar-nombre]').forEach(el => {
            el.textContent = obtenerIniciales(el.dataset.avatarNombre);
        });
    }

    function initNavActiva() {
        const ruta = window.location.pathname;
        let mejor = null;
        document.querySelectorAll('.nav-cancha .nav-link').forEach(link => {
            const href = link.getAttribute('href');
            if (!href) return;
            if (ruta === href || (href !== '/' && href !== '/admin' && ruta.startsWith(href + '/'))) {
                if (!mejor || href.length > mejor.getAttribute('href').length) {
                    mejor = link;
                }
            }
        });
        if (mejor) mejor.classList.add('activo');
    }

    function initToasts() {
        const contenedor = document.querySelector('[data-toast-contenedor]');
        if (!contenedor) return;
        const alertas = contenedor.querySelectorAll('.alert');
        if (alertas.length === 0) return;

        contenedor.classList.add('toast-flotante');
        alertas.forEach(alerta => {
            const cerrar = () => {
                alerta.classList.remove('show');
                setTimeout(() => alerta.remove(), 180);
            };
            const btn = alerta.querySelector('.btn-close');
            if (btn) btn.addEventListener('click', cerrar);
            setTimeout(cerrar, 5000);
        });
    }

    function initDeporteBadges() {
        document.querySelectorAll('[data-deporte-badge]').forEach(el => {
            const clave = (el.dataset.deporteBadge || '').trim().toUpperCase();
            const cfg = DEPORTES[clave];
            if (cfg) el.classList.add(cfg.clase);
        });
        document.querySelectorAll('[data-deporte-acento]').forEach(el => {
            const clave = (el.dataset.deporteAcento || '').trim().toUpperCase();
            const cfg = DEPORTES[clave];
            if (cfg) el.classList.add(cfg.acento);
        });
    }

    function initCountdowns() {
        const nodos = document.querySelectorAll('[data-vence]');
        if (nodos.length === 0) return;

        function actualizar() {
            const ahora = Date.now();
            nodos.forEach(el => {
                const target = new Date(el.dataset.vence).getTime();
                if (Number.isNaN(target)) return;
                const diff = target - ahora;
                el.classList.remove('tiempo-alerta', 'tiempo-critico');

                if (diff <= 0) {
                    el.textContent = 'Plazo vencido';
                    el.classList.add('tiempo-critico');
                    return;
                }
                const totalSeg = Math.floor(diff / 1000);
                const hrs = Math.floor(totalSeg / 3600);
                const mins = Math.floor((totalSeg % 3600) / 60);
                const segs = totalSeg % 60;
                const pad = n => (n < 10 ? '0' + n : String(n));

                if (hrs > 0) {
                    el.textContent = `Quedan ${hrs}h ${pad(mins)}m ${pad(segs)}s`;
                } else {
                    el.textContent = `Quedan ${mins}m ${pad(segs)}s`;
                }

                if (diff < 3600000) {
                    el.classList.add('tiempo-critico');
                } else if (diff < 4 * 3600000) {
                    el.classList.add('tiempo-alerta');
                }
            });
        }

        actualizar();
        const timer = setInterval(() => {
            const activos = Array.from(nodos).some(el => {
                const target = new Date(el.dataset.vence).getTime();
                return target > Date.now();
            });
            actualizar();
            if (!activos) clearInterval(timer);
        }, 1000);
    }

    function initNuevaReserva() {
        const tipoSelect = document.getElementById('idTipoCancha');
        const canchaSelect = document.getElementById('idCancha');
        const fechaInput = document.getElementById('fecha');
        const horaInicioSelect = document.getElementById('horaInicio');
        const horasSelect = document.getElementById('horas');
        const tiraHoras = document.getElementById('tiraHoras');
        if (!tipoSelect || !canchaSelect || !fechaInput || !horaInicioSelect || !horasSelect || !tiraHoras) return;

        const deporteCards = document.getElementById('deporteCards');
        const canchaChips = document.getElementById('canchaChips');
        const btnMenosHoras = document.getElementById('btnMenosHoras');
        const btnMasHoras = document.getElementById('btnMasHoras');
        const horasValorTexto = document.getElementById('horasValorTexto');
        const resumenTarifa = document.getElementById('resumenTarifa');
        const resumenHorario = document.getElementById('resumenHorario');
        const resumenTotal = document.getElementById('resumenTotal');
        const resumenParticipantes = document.getElementById('resumenParticipantes');
        const ocupadosLista = document.getElementById('ocupadosLista');
        const selectorPanel = document.getElementById('panelSelectorReserva');

        document.querySelectorAll('[data-solo-js]').forEach(el => el.classList.remove('d-none'));
        document.querySelectorAll('[data-sin-js]').forEach(el => el.classList.add('d-none'));

        let ocupadosCache = [];
        let ultimoTotalMostrado = 0;
        const estadoTexto = {
            BORRADOR: 'Armando lista',
            PENDIENTE_PAGO: 'Por cancelar (pago pendiente)',
            CONFIRMADA: 'Reservada'
        };

        const pad2 = n => (n < 10 ? '0' + n : String(n));

        function ahoraLimaMs() {
            const fmt = new Intl.DateTimeFormat('en-CA', {
                timeZone: 'America/Lima',
                year: 'numeric', month: '2-digit', day: '2-digit',
                hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false
            });
            const parts = {};
            fmt.formatToParts(new Date()).forEach(p => { parts[p.type] = p.value; });
            const hr = parts.hour === '24' ? '00' : parts.hour;
            return new Date(`${parts.year}-${parts.month}-${parts.day}T${hr}:${parts.minute}:${parts.second}-05:00`).getTime();
        }

        function deporteActualConfig() {
            const opt = tipoSelect.options[tipoSelect.selectedIndex];
            const nombre = opt ? (opt.dataset.nombre || '').toUpperCase() : '';
            return DEPORTES[nombre] || { color: '#102A43', fondo: '#EEF4FA', texto: '#FFFFFF', icono: 'bi-trophy' };
        }

        function aplicarColorDeporte() {
            const cfg = deporteActualConfig();
            if (selectorPanel) {
                selectorPanel.style.setProperty('--deporte-color', cfg.color);
                selectorPanel.style.setProperty('--deporte-fondo', cfg.fondo);
                selectorPanel.style.setProperty('--deporte-texto', cfg.texto);
            }
        }

        function renderDeporteCards() {
            if (!deporteCards) return;
            deporteCards.innerHTML = '';
            Array.from(tipoSelect.options).forEach(opt => {
                const nombre = (opt.dataset.nombre || opt.textContent).toUpperCase();
                const cfg = DEPORTES[nombre] || { color: '#102A43', fondo: '#EEF4FA', icono: 'bi-trophy' };
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'deporte-card' + (opt.value === tipoSelect.value ? ' activo' : '');
                btn.style.setProperty('--deporte-color', cfg.color);
                btn.style.setProperty('--deporte-fondo', cfg.fondo);
                btn.innerHTML = `
                    <span class="d-flex justify-content-between align-items-center w-100">
                        <i class="bi ${cfg.icono}" style="color: ${cfg.color}; font-size: 1.15rem;" aria-hidden="true"></i>
                        <span class="marcador small" style="font-size: 0.95rem;">S/ ${parseFloat(opt.dataset.tarifa || '0').toFixed(2)}/h</span>
                    </span>
                    <span class="fw-semibold small mt-1">${opt.dataset.etiqueta || opt.textContent}</span>
                `;
                btn.addEventListener('click', () => {
                    tipoSelect.value = opt.value;
                    tipoSelect.dispatchEvent(new Event('change'));
                });
                deporteCards.appendChild(btn);
            });
        }

        function renderCanchaChips() {
            if (!canchaChips) return;
            canchaChips.innerHTML = '';
            const cfg = deporteActualConfig();
            Array.from(canchaSelect.options).forEach(opt => {
                if (opt.hidden || opt.disabled) return;
                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'cancha-chip' + (opt.value === canchaSelect.value ? ' activo' : '');
                btn.style.setProperty('--deporte-color', cfg.color);
                btn.style.setProperty('--deporte-fondo', cfg.fondo);
                btn.innerHTML = `
                    <div class="small fw-semibold">${opt.dataset.nombre || opt.textContent}</div>
                    <div class="text-muted" style="font-size: 0.75rem;">${opt.dataset.ubicacion || ''}</div>
                `;
                btn.addEventListener('click', () => {
                    canchaSelect.value = opt.value;
                    canchaSelect.dispatchEvent(new Event('change'));
                });
                canchaChips.appendChild(btn);
            });
        }

        function estaHoraOcupada(hora) {
            return ocupadosCache.some(slot => {
                const ini = parseInt((slot.horaInicio || '0').split(':')[0], 10);
                const fin = parseInt((slot.horaFin || '0').split(':')[0], 10);
                return hora >= ini && hora < fin;
            });
        }

        function cumple24Horas(hora) {
            if (!fechaInput.value) return false;
            const slotMs = new Date(`${fechaInput.value}T${pad2(hora)}:00:00-05:00`).getTime();
            return (slotMs - ahoraLimaMs()) >= 24 * 3600000;
        }

        function ajustarHorasDisponibles() {
            const inicio = parseInt(horaInicioSelect.value || '7', 10);
            let horas = parseInt(horasSelect.value || '1', 10);
            if (horas > 4) horas = 4;
            while (horas > 1 && (inicio + horas > 23 || estaHoraOcupada(inicio + horas - 1))) {
                horas--;
            }
            horasSelect.value = String(horas);
            if (horasValorTexto) horasValorTexto.textContent = `${horas} ${horas === 1 ? 'hora' : 'horas'}`;
            if (btnMenosHoras) btnMenosHoras.disabled = horas <= 1;
            if (btnMasHoras) btnMasHoras.disabled = (horas >= 4 || inicio + horas >= 23 || estaHoraOcupada(inicio + horas));
        }

        function renderTiraHoras() {
            tiraHoras.innerHTML = '';
            const inicio = parseInt(horaInicioSelect.value || '7', 10);
            const horas = parseInt(horasSelect.value || '1', 10);
            const fin = inicio + horas;

            for (let h = 7; h <= 22; h++) {
                const ocupada = estaHoraOcupada(h);
                const anticipacionOk = cumple24Horas(h);
                const deshabilitada = ocupada || !anticipacionOk;
                const seleccionada = !deshabilitada && h >= inicio && h < fin;

                const btn = document.createElement('button');
                btn.type = 'button';
                btn.className = 'hora-slot';
                if (ocupada) btn.classList.add('ocupado', 'ocupado-reserva');
                else if (!anticipacionOk) btn.classList.add('ocupado');
                if (seleccionada) btn.classList.add('seleccionado');
                btn.disabled = deshabilitada;
                btn.textContent = `${pad2(h)}:00`;
                btn.setAttribute('aria-pressed', seleccionada ? 'true' : 'false');
                if (ocupada) btn.title = 'Horario ocupado';
                else if (!anticipacionOk) btn.title = 'Requiere al menos 24 horas de anticipación';

                btn.addEventListener('click', () => {
                    horaInicioSelect.value = String(h);
                    ajustarHorasDisponibles();
                    renderTiraHoras();
                    actualizarResumen();
                });
                tiraHoras.appendChild(btn);
            }
        }

        function animarTotal(nuevoTotal) {
            if (!resumenTotal) return;
            const inicio = ultimoTotalMostrado;
            ultimoTotalMostrado = nuevoTotal;
            if (window.matchMedia('(prefers-reduced-motion: reduce)').matches || inicio === nuevoTotal) {
                resumenTotal.textContent = 'S/ ' + nuevoTotal.toFixed(2);
                return;
            }
            const t0 = performance.now();
            const duracion = 180;
            function paso(ahora) {
                const p = Math.min(1, (ahora - t0) / duracion);
                const valor = inicio + (nuevoTotal - inicio) * p;
                resumenTotal.textContent = 'S/ ' + valor.toFixed(2);
                if (p < 1) requestAnimationFrame(paso);
            }
            requestAnimationFrame(paso);
        }

        function actualizarResumen() {
            const opt = canchaSelect.options[canchaSelect.selectedIndex];
            const tarifa = opt ? parseFloat(opt.dataset.tarifa || '0') : 0;
            const min = opt ? opt.dataset.min : '-';
            const max = opt ? opt.dataset.max : '-';
            const inicio = parseInt(horaInicioSelect.value || '7', 10);
            const horas = parseInt(horasSelect.value || '1', 10);
            const fin = inicio + horas;
            const total = tarifa * horas;

            if (resumenTarifa) resumenTarifa.textContent = `S/ ${tarifa.toFixed(2)} × ${horas}h`;
            animarTotal(total);
            if (resumenHorario) {
                resumenHorario.textContent = fin <= 23
                    ? `${pad2(inicio)}:00 - ${pad2(fin)}:00`
                    : 'Supera las 23:00';
            }
            if (resumenParticipantes) {
                resumenParticipantes.textContent = `Participantes permitidos: ${min} a ${max} (incluyéndote).`;
            }
        }

        function filtrarCanchasPorTipo() {
            const tipo = tipoSelect.value;
            let primeraVisible = null;
            let actualVisible = false;
            for (const opt of canchaSelect.options) {
                const coincide = opt.dataset.tipo === tipo;
                opt.hidden = !coincide;
                opt.disabled = !coincide;
                if (coincide && !primeraVisible) primeraVisible = opt;
                if (coincide && opt.value === canchaSelect.value) actualVisible = true;
            }
            if (!actualVisible && primeraVisible) canchaSelect.value = primeraVisible.value;

            aplicarColorDeporte();
            renderDeporteCards();
            renderCanchaChips();
            ajustarHorasDisponibles();
            actualizarResumen();
            cargarOcupados();
        }

        async function cargarOcupados() {
            const idCancha = canchaSelect.value;
            const fecha = fechaInput.value;
            if (!idCancha || !fecha) {
                ocupadosCache = [];
                renderTiraHoras();
                return;
            }
            try {
                const resp = await fetch(`/reservas/ocupadas?idCancha=${encodeURIComponent(idCancha)}&fecha=${encodeURIComponent(fecha)}`);
                ocupadosCache = await resp.json();
                ajustarHorasDisponibles();
                renderTiraHoras();
                actualizarResumen();
                if (ocupadosLista) {
                    if (!ocupadosCache || ocupadosCache.length === 0) {
                        ocupadosLista.innerHTML = '<div class="small text-success fw-medium">No hay horarios ocupados para esta fecha.</div>';
                    } else {
                        ocupadosLista.innerHTML = ocupadosCache.map(slot => {
                            const label = estadoTexto[slot.estado] || slot.estado;
                            return `<div class="slot-ocupado rounded px-3 py-2 d-flex justify-content-between align-items-center small">
                                        <strong class="tabular">${slot.horaInicio} - ${slot.horaFin}</strong>
                                        <span>${label}</span>
                                    </div>`;
                        }).join('');
                    }
                }
            } catch (e) {
                if (ocupadosLista) {
                    ocupadosLista.innerHTML = '<span class="text-danger small">No se pudo consultar la disponibilidad.</span>';
                }
            }
        }

        if (btnMenosHoras) {
            btnMenosHoras.addEventListener('click', () => {
                const actual = parseInt(horasSelect.value || '1', 10);
                if (actual > 1) {
                    horasSelect.value = String(actual - 1);
                    ajustarHorasDisponibles();
                    renderTiraHoras();
                    actualizarResumen();
                }
            });
        }
        if (btnMasHoras) {
            btnMasHoras.addEventListener('click', () => {
                const actual = parseInt(horasSelect.value || '1', 10);
                if (actual < 4) {
                    horasSelect.value = String(actual + 1);
                    ajustarHorasDisponibles();
                    renderTiraHoras();
                    actualizarResumen();
                }
            });
        }

        tipoSelect.addEventListener('change', filtrarCanchasPorTipo);
        canchaSelect.addEventListener('change', () => { renderCanchaChips(); actualizarResumen(); cargarOcupados(); });
        fechaInput.addEventListener('change', () => { cargarOcupados(); });
        horaInicioSelect.addEventListener('change', () => { ajustarHorasDisponibles(); renderTiraHoras(); actualizarResumen(); });
        horasSelect.addEventListener('change', () => { ajustarHorasDisponibles(); renderTiraHoras(); actualizarResumen(); });

        filtrarCanchasPorTipo();
    }

    function initBusquedaParticipantes() {
        const input = document.getElementById('inputBuscarJugador');
        const form = document.getElementById('formBuscarJugador');
        const resultados = document.getElementById('contenedorResultadosBusqueda');
        if (!input || !form || !resultados) return;

        let timer = null;
        let controller = null;

        async function consultar(q) {
            if (controller) controller.abort();
            controller = new AbortController();
            const url = new URL(form.action, window.location.origin);
            url.searchParams.set('q', q);
            try {
                const resp = await fetch(url.toString(), { signal: controller.signal });
                if (!resp.ok) return;
                const html = await resp.text();
                const doc = new DOMParser().parseFromString(html, 'text/html');
                const nuevo = doc.getElementById('contenedorResultadosBusqueda');
                if (nuevo) {
                    resultados.innerHTML = nuevo.innerHTML;
                    initAvatares();
                }
            } catch (err) {
                if (err.name !== 'AbortError') {
                    // Respaldo silencioso al envío normal del formulario
                }
            }
        }

        input.addEventListener('input', () => {
            clearTimeout(timer);
            const valor = input.value.trim();
            timer = setTimeout(() => {
                if (valor.length >= 2 || valor.length === 0) {
                    consultar(valor);
                }
            }, 300);
        });
    }

    function initConfirmacionesEnPagina() {
        document.querySelectorAll('[data-confirm-panel]').forEach(panel => {
            panel.classList.add('d-none');
        });
        document.querySelectorAll('[data-confirm-abrir]').forEach(btn => {
            btn.classList.remove('d-none');
            btn.addEventListener('click', () => {
                const panel = document.getElementById(btn.dataset.confirmAbrir);
                if (!panel) return;
                panel.classList.remove('d-none');
                btn.classList.add('d-none');
            });
        });
        document.querySelectorAll('[data-confirm-cerrar]').forEach(btn => {
            btn.addEventListener('click', () => {
                const panel = document.getElementById(btn.dataset.confirmCerrar);
                const disparador = document.querySelector(`[data-confirm-abrir="${btn.dataset.confirmCerrar}"]`);
                if (panel) panel.classList.add('d-none');
                if (disparador) disparador.classList.remove('d-none');
            });
        });
    }

    function initContadorCaracteres() {
        document.querySelectorAll('textarea[maxlength][data-contador]').forEach(area => {
            const out = document.getElementById(area.dataset.contador);
            if (!out) return;
            const max = area.getAttribute('maxlength');
            const actualizar = () => {
                out.textContent = `${area.value.length} / ${max}`;
            };
            area.addEventListener('input', actualizar);
            actualizar();
        });
    }

    document.addEventListener('DOMContentLoaded', () => {
        initAvatares();
        initNavActiva();
        initToasts();
        initDeporteBadges();
        initCountdowns();
        initNuevaReserva();
        initBusquedaParticipantes();
        initConfirmacionesEnPagina();
        initContadorCaracteres();
    });
})();

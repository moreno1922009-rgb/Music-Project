#!/usr/bin/python3
"""Oceans Desktop for Linux, a GTK and GStreamer player."""
import json
import sys
from dataclasses import dataclass
from pathlib import Path
from threading import Thread
from urllib.parse import quote, urlencode
from urllib.request import Request, urlopen

import gi

gi.require_version("Gtk", "3.0")
gi.require_version("Gdk", "3.0")
gi.require_version("Gst", "1.0")
from gi.repository import Gdk, Gio, GLib, Gst, Gtk, Pango

VERSION = "0.1.0"
DATA = Path(__file__).resolve().parent / "data"
API = "https://api.audius.co/v1"
TIMEOUT = 12


@dataclass(frozen=True)
class Track:
    title: str
    artist: str
    uri: str


DEMO = Track("Pulso azul", "Oceans · Demo sin conexión", (DATA / "pulso.wav").as_uri())


def search_catalog(query):
    params = urlencode({"query": query, "app_name": "Oceans", "limit": 30})
    request = Request(f"{API}/tracks/search?{params}", headers={
        "Accept": "application/json",
        "User-Agent": f"Oceans Desktop/{VERSION}",
    })
    with urlopen(request, timeout=TIMEOUT) as response:
        body = json.loads(response.read(2_000_000))
    tracks, seen = [], set()
    for item in body["data"]:
        track_id = item.get("id")
        if not track_id or track_id in seen:
            continue
        if not item.get("is_streamable", True) or not item.get("is_available", True):
            continue
        if (item.get("access") or {}).get("stream") is False:
            continue
        if any(item.get(flag) for flag in (
            "is_stream_gated", "is_unlisted", "is_delete", "is_scheduled_release",
        )):
            continue
        title = item.get("title")
        if not title:
            continue
        artist = (item.get("user") or {}).get("name") or "Artista desconocido"
        stream = f"{API}/tracks/{quote(str(track_id), safe='')}/stream?app_name=Oceans"
        tracks.append(Track(title, artist, stream))
        seen.add(track_id)
    return tracks


def format_time(seconds):
    whole = int(max(0, seconds))
    return f"{whole // 60}:{whole % 60:02}"


def label(text, css=None, align=0):
    widget = Gtk.Label(label=text, xalign=align)
    if css:
        widget.get_style_context().add_class(css)
    return widget


class OceansWindow(Gtk.ApplicationWindow):
    def __init__(self, app):
        super().__init__(application=app, title="Oceans · Escritorio")
        self.set_default_size(860, 630)
        self.set_size_request(525, 420)
        self.connect("destroy", self.close_player)
        self.alive = True
        self.request_id = 0
        self.queue = []
        self.index = -1
        self.wants_playing = False
        self.buffering = False
        self.refreshing_progress = False
        self.dragging_progress = False

        self.player = Gst.ElementFactory.make("playbin", "oceans")
        if self.player is None:
            raise RuntimeError("Falta el reproductor base de GStreamer.")
        self.player.set_property("volume", 0.75)
        self.player.connect("source-setup", self.configure_source)
        self.bus = self.player.get_bus()
        self.bus.add_signal_watch()
        self.bus.connect("message", self.on_bus)
        self.refresh_id = GLib.timeout_add(300, self.update_progress)
        self.build_ui()

    def configure_source(self, _player, source):
        if source.find_property("user-agent") is not None:
            source.set_property("user-agent", f"Oceans Desktop/{VERSION}")

    def build_ui(self):
        main = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=14, margin=24)
        self.add(main)

        header = Gtk.Box(spacing=13)
        header.pack_start(Gtk.Image.new_from_file(str(DATA / "oceans.svg")), False, False, 0)
        headings = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=2)
        headings.pack_start(label("Oceans", "hero"), False, False, 0)
        headings.pack_start(label("Tu música en el escritorio", "muted"), False, False, 0)
        header.pack_start(headings, True, True, 0)
        demo = Gtk.Button(label="♪  Pulso azul")
        demo.set_tooltip_text("Reproducir la demo sin conexión")
        demo.set_valign(Gtk.Align.CENTER)
        demo.connect("clicked", lambda *_: self.play_queue([DEMO], 0))
        header.pack_end(demo, False, False, 0)
        main.pack_start(header, False, False, 0)

        search = Gtk.Box(spacing=10)
        self.query = Gtk.SearchEntry(placeholder_text="Busca una canción o un artista en Audius")
        self.query.connect("activate", self.submit_search)
        search.pack_start(self.query, True, True, 0)
        button = Gtk.Button(label="Buscar")
        button.get_style_context().add_class("accent")
        button.connect("clicked", self.submit_search)
        search.pack_start(button, False, False, 0)
        main.pack_start(search, False, False, 0)

        self.search_status = label("Busca música o reproduce la demo incluida.", "muted")
        main.pack_start(self.search_status, False, False, 0)

        self.results = Gtk.ListBox()
        self.results.set_selection_mode(Gtk.SelectionMode.NONE)
        self.results.connect("row-activated", self.activate_track)
        scroll = Gtk.ScrolledWindow()
        scroll.set_policy(Gtk.PolicyType.NEVER, Gtk.PolicyType.AUTOMATIC)
        scroll.add(self.results)
        main.pack_start(scroll, True, True, 0)

        panel = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=8)
        panel.get_style_context().add_class("player")
        main.pack_start(panel, False, False, 0)
        self.now_title = label("Reproductor", "title")
        self.now_title.set_ellipsize(Pango.EllipsizeMode.END)
        self.play_status = label("Ninguna pista seleccionada", "muted")
        self.play_status.set_ellipsize(Pango.EllipsizeMode.END)
        panel.pack_start(self.now_title, False, False, 0)
        panel.pack_start(self.play_status, False, False, 0)

        progress = Gtk.Box(spacing=9)
        self.elapsed = label("0:00", "muted")
        self.total = label("0:00", "muted")
        self.seek = Gtk.Scale.new_with_range(Gtk.Orientation.HORIZONTAL, 0, 1, 0.1)
        self.seek.set_draw_value(False)
        self.seek.set_sensitive(False)
        self.seek.get_accessible().set_name("Posición de reproducción")
        self.seek.connect("button-press-event", self.start_seek)
        self.seek.connect("button-release-event", self.finish_seek)
        self.seek.connect("value-changed", self.seek_changed)
        progress.pack_start(self.elapsed, False, False, 0)
        progress.pack_start(self.seek, True, True, 0)
        progress.pack_end(self.total, False, False, 0)
        panel.pack_start(progress, False, False, 0)

        actions = Gtk.Box(spacing=8)
        self.previous = Gtk.Button(label="Anterior")
        self.previous.connect("clicked", lambda *_: self.go_to(self.index - 1))
        self.play = Gtk.Button(label="Reproducir")
        self.play.get_style_context().add_class("accent")
        self.play.connect("clicked", self.toggle_play)
        self.next = Gtk.Button(label="Siguiente")
        self.next.connect("clicked", lambda *_: self.go_to(self.index + 1))
        for control in (self.previous, self.play, self.next):
            control.set_sensitive(False)
            actions.pack_start(control, False, False, 0)
        volume = Gtk.Scale.new_with_range(Gtk.Orientation.HORIZONTAL, 0, 100, 1)
        volume.set_size_request(96, -1)
        volume.set_value(75)
        volume.set_draw_value(False)
        volume.get_accessible().set_name("Volumen")
        volume.connect("value-changed", lambda scale: self.player.set_property("volume", scale.get_value() / 100))
        actions.pack_end(volume, False, False, 0)
        actions.pack_end(label("Volumen", "muted"), False, False, 0)
        panel.pack_start(actions, False, False, 0)

    def submit_search(self, *_):
        query = self.query.get_text().strip()
        if not query:
            self.search_status.set_text("Escribe el nombre de una canción o un artista.")
            return
        self.request_id += 1
        request_id = self.request_id
        self.search_status.set_text("Buscando en Audius…")
        Thread(target=self.load_results, args=(request_id, query), daemon=True).start()

    def load_results(self, request_id, query):
        try:
            tracks = search_catalog(query)
        except (OSError, ValueError, KeyError, TypeError):
            GLib.idle_add(self.show_results, request_id, None)
        else:
            GLib.idle_add(self.show_results, request_id, tracks)

    def show_results(self, request_id, tracks):
        if not self.alive or request_id != self.request_id:
            return GLib.SOURCE_REMOVE
        for row in self.results.get_children():
            self.results.remove(row)
        if tracks is None:
            self.search_status.set_text("Audius no respondió. Revisa la conexión e intenta de nuevo.")
            return GLib.SOURCE_REMOVE
        self.search_status.set_text(
            f"{len(tracks)} pistas disponibles" if tracks else "No se encontraron pistas reproducibles."
        )
        for index, track in enumerate(tracks):
            row = Gtk.ListBoxRow()
            row.track_list, row.track_index = tracks, index
            box = Gtk.Box(spacing=12, margin=12)
            box.pack_start(label(f"{index + 1:02}", "muted"), False, False, 0)
            text = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=3)
            title = label(track.title, "title")
            title.set_ellipsize(Pango.EllipsizeMode.END)
            artist = label(track.artist, "muted")
            artist.set_ellipsize(Pango.EllipsizeMode.END)
            text.pack_start(title, False, False, 0)
            text.pack_start(artist, False, False, 0)
            box.pack_start(text, True, True, 0)
            box.pack_end(label("▶", "wave"), False, False, 0)
            row.add(box)
            self.results.add(row)
        self.results.show_all()
        return GLib.SOURCE_REMOVE

    def activate_track(self, _list, row):
        self.play_queue(row.track_list, row.track_index)

    def play_queue(self, tracks, index):
        self.queue = tracks
        self.go_to(index)

    def go_to(self, index):
        if not 0 <= index < len(self.queue):
            return
        track = self.queue[index]
        self.player.set_state(Gst.State.NULL)
        self.index = index
        self.buffering = False
        self.wants_playing = True
        self.player.set_property("uri", track.uri)
        self.player.set_state(Gst.State.PLAYING)
        self.now_title.set_text(track.title)
        self.play_status.set_text(f"{track.artist} · Cargando…")
        self.play.set_sensitive(True)
        self.play.set_label("Pausar")
        self.previous.set_sensitive(index > 0)
        self.next.set_sensitive(index < len(self.queue) - 1)
        self.update_progress()

    def toggle_play(self, *_):
        self.wants_playing = not self.wants_playing
        state = Gst.State.PLAYING if self.wants_playing and not self.buffering else Gst.State.PAUSED
        self.player.set_state(state)
        self.play.set_label("Pausar" if self.wants_playing else "Reproducir")

    def on_bus(self, _bus, message):
        if message.type == Gst.MessageType.ERROR:
            self.player.set_state(Gst.State.NULL)
            self.wants_playing = False
            self.buffering = False
            self.play.set_label("Reintentar")
            self.play_status.set_text("Pista no disponible o problema de conexión.")
            self.update_progress()
        elif message.type == Gst.MessageType.EOS:
            if self.index + 1 < len(self.queue):
                self.go_to(self.index + 1)
            else:
                self.player.set_state(Gst.State.NULL)
                self.wants_playing = False
                self.play.set_label("Reproducir")
                self.play_status.set_text("Fin de la cola")
                self.update_progress()
        elif message.type == Gst.MessageType.BUFFERING:
            self.buffering = message.parse_buffering() < 100
            if self.wants_playing:
                self.player.set_state(Gst.State.PAUSED if self.buffering else Gst.State.PLAYING)
        elif message.type == Gst.MessageType.STATE_CHANGED and message.src == self.player and self.index >= 0:
            _, state, _ = message.parse_state_changed()
            if state == Gst.State.PLAYING:
                self.play_status.set_text(self.queue[self.index].artist)

    def start_seek(self, *_):
        self.dragging_progress = True
        return False

    def finish_seek(self, *_):
        self.dragging_progress = False
        self.apply_seek()
        return False

    def seek_changed(self, *_):
        if not self.refreshing_progress and not self.dragging_progress:
            self.apply_seek()

    def apply_seek(self):
        self.player.seek_simple(Gst.Format.TIME, Gst.SeekFlags.FLUSH | Gst.SeekFlags.KEY_UNIT,
                                int(self.seek.get_value() * Gst.SECOND))

    def update_progress(self):
        pos_ok, position = self.player.query_position(Gst.Format.TIME)
        dur_ok, duration = self.player.query_duration(Gst.Format.TIME)
        playable = dur_ok and duration > 0
        self.seek.set_sensitive(playable)
        self.refreshing_progress = True
        try:
            if not self.dragging_progress:
                self.seek.set_range(0, duration / Gst.SECOND if playable else 1)
                self.seek.set_value(position / Gst.SECOND if pos_ok and playable else 0)
            self.elapsed.set_text(format_time(position / Gst.SECOND if pos_ok else 0))
            self.total.set_text(format_time(duration / Gst.SECOND if playable else 0))
        finally:
            self.refreshing_progress = False
        return GLib.SOURCE_CONTINUE

    def close_player(self, *_):
        self.alive = False
        GLib.source_remove(self.refresh_id)
        self.bus.remove_signal_watch()
        self.player.set_state(Gst.State.NULL)


def activate(app):
    window = app.get_active_window()
    if window is None:
        provider = Gtk.CssProvider()
        provider.load_from_path(str(DATA / "oceans.css"))
        Gtk.StyleContext.add_provider_for_screen(
            Gdk.Screen.get_default(), provider, Gtk.STYLE_PROVIDER_PRIORITY_APPLICATION,
        )
        window = OceansWindow(app)
        window.show_all()
    window.present()


def main():
    if "--version" in sys.argv:
        print(f"Oceans Desktop {VERSION}")
        return 0
    Gst.init(None)
    app = Gtk.Application(application_id="io.github.oceans.Desktop", flags=Gio.ApplicationFlags.FLAGS_NONE)
    app.connect("activate", activate)
    return app.run(None)


if __name__ == "__main__":
    sys.exit(main())

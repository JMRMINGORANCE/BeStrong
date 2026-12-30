"""Sube los .aab del móvil y del reloj a Google Play (API de publicación) en una sola edición.

Uso: play_upload.py <móvil.aab> <reloj.aab>
     play_upload.py --check-listings   (diagnóstico de la ficha: la prueba en una edición y la descarta, sin publicar)
Variables: PLAY_SERVICE_ACCOUNT_JSON (clave de la cuenta de servicio), PLAY_PACKAGE (paquete, «com.copidev.bestrong» por
defecto), PLAY_TRACK (canal del móvil, «alpha» por defecto), PLAY_WEAR_TRACK (canal del reloj; si no existe se busca el
canal de Wear OS que ya tenga versiones), BESTRONG_VERSION (nombre de la versión).
Las notas de la versión salen de fastlane/metadata/android/<idioma>/changelogs/default.txt.
La ficha de Play (title.txt, short_description.txt, full_description.txt de cada idioma) se actualiza antes, en otra
edición: si falla (p. ej. la cuenta de servicio no tiene permiso para la ficha), solo avisa y la versión se sube igual.
Las notas solo se envían en los idiomas que ya tiene la ficha (Play rechaza notas en idiomas que no están en ella).
Mientras la app no esté publicada (borrador en Play Console), Play solo acepta versiones en borrador: se suben así y
hay que enviar a revisión esa primera versión a mano desde Play Console.
"""
import json
import os
import sys
from pathlib import Path
from urllib.parse import quote

from google.auth.transport.requests import AuthorizedSession
from google.oauth2 import service_account

PACKAGE = os.environ.get("PLAY_PACKAGE") or "com.copidev.bestrong"
API = f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{PACKAGE}"
UPLOAD = f"https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/{PACKAGE}"


class PlayError(Exception):
    pass


def describe(response):
    """Error de la API en una sola línea. GitHub enmascara cada línea del secreto PLAY_SERVICE_ACCOUNT_JSON (también «{»),
    así que el JSON del error tal cual salía como «***» en los avisos: se extraen el estado, el motivo y el mensaje."""
    try:
        error = response.json().get("error", {})
        reasons = ", ".join(sorted({d.get("reason", "") for d in error.get("errors", []) if d.get("reason")}))
        parts = [error.get("status", ""), reasons, error.get("message", "")]
        text = " · ".join(p for p in parts if p)
    except ValueError:
        text = response.text
    where = f"{response.request.method} {response.url.split('/applications/')[-1]}"
    return f"Error de Google Play ({response.status_code} en {where}): " + " ".join(text.split())


def check(response):
    if not response.ok:
        raise PlayError(describe(response))
    return response.json()


def commit(session, edit):
    """Confirma la edición. Si Play no deja enviarla a revisión sola (p. ej. tras un rechazo), la confirma sin enviarla."""
    response = session.post(f"{API}/edits/{edit}:commit")
    if not response.ok and "changesNotSentForReview" in response.text:
        check(session.post(f"{API}/edits/{edit}:commit", params={"changesNotSentForReview": "true"}))
        print("::warning::Google Play no permite enviar estos cambios a revisión automáticamente: están guardados y hay que "
              "enviarlos a mano desde Play Console › Resumen de publicación.")
        return
    check(response)


def release_notes():
    notes = []
    for path in sorted(Path("fastlane/metadata/android").glob("*/changelogs/default.txt")):
        text = path.read_text(encoding="utf-8").strip()
        if text:
            notes.append({"language": path.parent.parent.name, "text": text[:500]})
    return notes


LISTING_FIELDS = {"title": 30, "shortDescription": 80, "fullDescription": 4000}
LISTING_FILES = {"title": "title.txt", "shortDescription": "short_description.txt", "fullDescription": "full_description.txt"}


def listings():
    result = {}
    for folder in sorted(p for p in Path("fastlane/metadata/android").iterdir() if p.is_dir()):
        fields = {}
        for field, name in LISTING_FILES.items():
            path = folder / name
            if path.is_file():
                text = path.read_text(encoding="utf-8").strip()
                if text:
                    fields[field] = text[:LISTING_FIELDS[field]]
        if fields:
            result[folder.name] = fields
    return result


def listing_body(current, language, fields):
    """Ficha completa de un idioma para el PUT. Play exige título: un idioma nuevo sin title.txt daba
    «403 This app has no title for language ca», así que se usa el título de la ficha que ya exista (o «BeStrong»)."""
    body = {**current.get(language, {}), "language": language, **fields}
    if not body.get("title"):
        body["title"] = next((item["title"] for item in current.values() if item.get("title")), "BeStrong")
    return body


def update_listings(session):
    wanted = listings()
    if not wanted:
        return
    edit = check(session.post(f"{API}/edits"))["id"]
    current = {
        item["language"]: item
        for item in check(session.get(f"{API}/edits/{edit}/listings")).get("listings", [])
    }
    changed = False
    for language, fields in wanted.items():
        old = current.get(language, {})
        if all(old.get(k) == v for k, v in fields.items()):
            continue
        # PUT crea la ficha del idioma si aún no existe (PATCH da 404); se conservan los campos que no se envían
        check(session.put(f"{API}/edits/{edit}/listings/{language}", json=listing_body(current, language, fields)))
        print(f"Ficha de Play actualizada: {language} ({', '.join(fields)})")
        changed = True
    changed = update_screenshots(session, edit) or changed
    changed = update_icons(session, edit) or changed
    if changed:
        commit(session, edit)
    else:
        print("Ficha de Play sin cambios")


def update_screenshots(session, edit):
    """Capturas del móvil de cada idioma (fastlane/metadata/android/<idioma>/images/phoneScreenshots/*.png, por orden de
    nombre). Solo se tocan los idiomas que tienen carpeta: se borran las de Play y se suben estas. Las genera el flujo
    «Capturas de Play» a partir de PlayScreenshotsTest."""
    changed = False
    for folder in sorted(Path("fastlane/metadata/android").glob("*/images/phoneScreenshots")):
        shots = sorted(folder.glob("*.png"))[:8]
        if not shots:
            continue
        language = folder.parent.parent.name
        check(session.delete(f"{API}/edits/{edit}/listings/{language}/phoneScreenshots"))
        for shot in shots:
            with open(shot, "rb") as f:
                check(session.post(
                    f"{UPLOAD}/edits/{edit}/listings/{language}/phoneScreenshots", params={"uploadType": "media"}, data=f,
                    headers={"Content-Type": "image/png"}, timeout=120,
                ))
        print(f"Capturas de Play: {language} ({len(shots)})")
        changed = True
    return changed


def update_icons(session, edit):
    """Icono de la ficha (512×512) de cada idioma que tenga fastlane/metadata/android/<idioma>/images/icon.png."""
    changed = False
    for icon in sorted(Path("fastlane/metadata/android").glob("*/images/icon.png")):
        language = icon.parent.parent.name
        check(session.delete(f"{API}/edits/{edit}/listings/{language}/icon"))
        with open(icon, "rb") as f:
            check(session.post(
                f"{UPLOAD}/edits/{edit}/listings/{language}/icon", params={"uploadType": "media"}, data=f,
                headers={"Content-Type": "image/png"}, timeout=120,
            ))
        print(f"Icono de Play: {language}")
        changed = True
    return changed


def check_listings(session):
    """Diagnóstico sin efectos: prepara la ficha en una edición, la valida y descarta la edición (no publica nada)."""
    wanted = listings()
    edit = check(session.post(f"{API}/edits"))["id"]
    try:
        current = {i["language"]: i for i in check(session.get(f"{API}/edits/{edit}/listings")).get("listings", [])}
        print(f"Idiomas de la ficha en Play: {', '.join(sorted(current)) or 'ninguno'}")
        for language, fields in wanted.items():
            try:
                check(session.put(f"{API}/edits/{edit}/listings/{language}", json=listing_body(current, language, fields)))
                print(f"OK {language}")
            except PlayError as e:
                print(f"::error::Ficha {language}: {e}")
        # Prueba de un idioma que Play aún no tiene, sin título (el caso del 403 «no title for language»)
        probe = next(lang for lang in ("it-IT", "nl-NL", "pl-PL") if lang not in current and lang not in wanted)
        sample = next(iter(wanted.values()), {})
        fields = {k: v for k, v in sample.items() if k != "title"}
        try:
            check(session.put(f"{API}/edits/{edit}/listings/{probe}", json=listing_body(current, probe, fields)))
            print(f"OK idioma nuevo sin title.txt ({probe}, solo en esta edición)")
        except PlayError as e:
            print(f"::error::Idioma nuevo {probe}: {e}")
        check(session.post(f"{API}/edits/{edit}:validate"))
        print("Validación de la edición correcta")
    except PlayError as e:
        print(f"::error::{e}")
    finally:
        session.delete(f"{API}/edits/{edit}")
        print("Edición descartada: no se ha publicado nada")


def pick_wear_track(tracks, wanted):
    if wanted in tracks:
        return wanted
    # El canal cerrado del reloj tiene el nombre que se le dio en Play Console: se elige el de Wear OS con versiones
    used = [t for t, releases in tracks.items() if t.startswith("wear:") and t != "wear:production" and releases]
    if len(used) == 1:
        return used[0]
    sys.exit(f"No encuentro el canal del reloj «{wanted}». Canales: {', '.join(tracks)}. Pon el bueno en la variable PLAY_WEAR_TRACK.")


def upload(session, phone_aab, wear_aab, status):
    edit = check(session.post(f"{API}/edits"))["id"]
    tracks = {
        t["track"]: t.get("releases", [])
        for t in check(session.get(f"{API}/edits/{edit}/tracks")).get("tracks", [])
    }
    phone_track = os.environ.get("PLAY_TRACK") or "alpha"
    if phone_track not in tracks:
        sys.exit(f"No existe el canal del móvil «{phone_track}». Canales: {', '.join(tracks)}. Ponlo en la variable PLAY_TRACK.")
    wear_track = pick_wear_track(tracks, os.environ.get("PLAY_WEAR_TRACK") or "wear:Reloj - prueba cerrada")
    languages = {item["language"] for item in check(session.get(f"{API}/edits/{edit}/listings")).get("listings", [])}
    notes = [n for n in release_notes() if not languages or n["language"] in languages]
    version = os.environ.get("BESTRONG_VERSION", "")

    for aab, track in ((phone_aab, phone_track), (wear_aab, wear_track)):
        with open(aab, "rb") as f:
            bundle = check(session.post(
                f"{UPLOAD}/edits/{edit}/bundles", params={"uploadType": "media"}, data=f,
                headers={"Content-Type": "application/octet-stream"}, timeout=600,
            ))
        code = str(bundle["versionCode"])
        release = {"name": version or code, "versionCodes": [code], "status": status}
        if notes:
            release["releaseNotes"] = notes
        check(session.put(f"{API}/edits/{edit}/tracks/{quote(track, safe='')}", json={"track": track, "releases": [release]}))
        print(f"{Path(aab).name} (versionCode {code}) → {track} [{status}]")

    commit(session, edit)


def main():
    info = json.loads(os.environ["PLAY_SERVICE_ACCOUNT_JSON"])
    credentials = service_account.Credentials.from_service_account_info(
        info, scopes=["https://www.googleapis.com/auth/androidpublisher"],
    )
    session = AuthorizedSession(credentials)
    if sys.argv[1:] == ["--check-listings"]:
        check_listings(session)
        return
    phone_aab, wear_aab = sys.argv[1], sys.argv[2]

    try:
        update_listings(session)
    except PlayError as e:
        print(f"::warning::No se ha podido actualizar la ficha de Play: {e}")

    try:
        try:
            upload(session, phone_aab, wear_aab, "completed")
        except PlayError as e:
            if "draft" not in str(e):
                raise
            # App aún en borrador: Play solo admite versiones en borrador (se repite la subida en una edición nueva)
            print("::warning::La app aún no está publicada en Play: la versión se sube como borrador. "
                  "Envíala a revisión desde Play Console (Prueba cerrada) y las siguientes saldrán solas.")
            upload(session, phone_aab, wear_aab, "draft")
    except PlayError as e:
        sys.exit(str(e))
    print("Enviado a Google Play")


if __name__ == "__main__":
    main()

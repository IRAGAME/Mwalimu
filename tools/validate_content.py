#!/usr/bin/env python3
"""MWALIMU education core — validateur de contenu hors ligne.

Le script ne dépend ni d'Android, ni d'un moteur IA, ni d'Internet. Il vérifie :
  * la conformité aux schémas JSON Schema 2020-12 ;
  * l'unicité et la cohérence des identifiants ;
  * les références entre modules, séquences, leçons, ressources, exercices et évaluations ;
  * la présence et l'empreinte SHA-256 des fichiers de ressources ;
  * les règles de statut (DRAFT/REVIEW/VALIDATED/PUBLISHED) ;
  * l'absence de contenu linguistique non validé dans les squelettes DRAFT ;
  * l'interdiction des chemins absolus et des remontées « .. ».

Usage :
  python3 tools/validate_content.py
  python3 tools/validate_content.py --write-report
  python3 tools/validate_content.py --self-test
"""

from __future__ import annotations

import argparse
import copy
import hashlib
import json
import sys
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Iterable

from jsonschema import Draft202012Validator, FormatChecker
from referencing import Registry, Resource
from referencing.jsonschema import DRAFT202012

REPO_ROOT = Path(__file__).resolve().parent.parent
DEFAULT_CONTENT = REPO_ROOT / "app/src/main/assets/education"
DEFAULT_SCHEMAS = REPO_ROOT / "schemas"
GENERATOR = {"name": "validate_content.py", "version": "1.0.0"}
PILOT_MODULE = "BI-G1-KIR-001"
LINGUISTIC_BLOCK_TYPES = {"LETTER", "SYLLABLE", "WORD", "SENTENCE"}
LINGUISTIC_BOARD_ACTIONS = {"SHOW_LETTER", "SHOW_SYLLABLE", "SHOW_WORD"}


# ---------------------------------------------------------------------------
# Schémas
# ---------------------------------------------------------------------------


class SchemaSet:
    def __init__(self, schema_dir: Path):
        self.schema_dir = schema_dir.resolve()
        self.registry = Registry()
        self.schemas: dict[str, dict[str, Any]] = {}
        self._load()

    def _load(self) -> None:
        if not self.schema_dir.is_dir():
            raise ValueError(f"Dossier de schémas introuvable : {self.schema_dir}")
        for path in sorted(self.schema_dir.glob("*.schema.json")):
            try:
                data = json.loads(path.read_text(encoding="utf-8"))
            except json.JSONDecodeError as exc:
                raise ValueError(f"{path.name}: JSON invalide ({exc})") from exc
            uri = data.get("$id")
            if not uri:
                raise ValueError(f"{path.name}: champ $id manquant")
            resource = Resource.from_contents(data, default_specification=DRAFT202012)
            self.registry = self.registry.with_resource(uri, resource)
            self.schemas[path.name] = data
        if not self.schemas:
            raise ValueError(f"Aucun schéma trouvé dans {self.schema_dir}")

    def validator(self, name: str) -> Draft202012Validator:
        if name not in self.schemas:
            raise KeyError(f"Schéma inconnu : {name}")
        return Draft202012Validator(
            self.schemas[name],
            registry=self.registry,
            format_checker=FormatChecker(),
        )

    def errors(self, obj: Any, name: str) -> list[Any]:
        return list(self.validator(name).iter_errors(obj))


def format_errors(errors: Iterable[Any], limit: int = 8) -> str:
    formatted: list[str] = []
    for err in errors:
        location = "/".join(str(part) for part in err.absolute_path) or "$"
        formatted.append(f"{location}: {err.message}")
    if len(formatted) > limit:
        remaining = len(formatted) - limit
        formatted = formatted[:limit] + [f"… {remaining} autre(s) erreur(s)"]
    return " | ".join(formatted)


def print_errors(prefix: str, errors: Iterable[Any]) -> None:
    for err in errors:
        location = "/".join(str(part) for part in err.absolute_path) or "$"
        print(f"    {prefix} {location}: {err.message}")


# ---------------------------------------------------------------------------
# Utilitaires
# ---------------------------------------------------------------------------


def load_json(path: Path) -> Any:
    with path.open(encoding="utf-8") as handle:
        return json.load(handle)


def is_within(root: Path, candidate: Path) -> bool:
    try:
        candidate.resolve().relative_to(root.resolve())
        return True
    except ValueError:
        return False


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 256), b""):
            digest.update(chunk)
    return digest.hexdigest()


def now_utc() -> str:
    return datetime.now(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")


@dataclass
class Check:
    code: str
    status: str
    message: str
    path: str | None = None


class Checks:
    def __init__(self) -> None:
        self.items: list[Check] = []

    def add(self, code: str, ok: bool, message: str, path: str | None = None, warning: bool = False) -> None:
        status = "PASS" if ok else ("WARN" if warning else "FAIL")
        self.items.append(Check(code, status, message, path))

    def fail(self, code: str, message: str, path: str | None = None) -> None:
        self.add(code, False, message, path)

    def warn(self, code: str, message: str, path: str | None = None) -> None:
        self.add(code, False, message, path, warning=True)

    @property
    def failures(self) -> list[Check]:
        return [item for item in self.items if item.status == "FAIL"]

    @property
    def warnings(self) -> list[Check]:
        return [item for item in self.items if item.status == "WARN"]

    def as_dicts(self) -> list[dict[str, Any]]:
        return [
            {
                "code": item.code,
                "status": item.status,
                "message": item.message,
                "path": item.path,
            }
            for item in self.items
        ]


# ---------------------------------------------------------------------------
# Règles transverses réutilisables par l'auto-test
# ---------------------------------------------------------------------------


def verify_resource_file(module_dir: Path, resource: dict[str, Any]) -> list[str]:
    """Vérifie le chemin, la taille et l'empreinte d'une ressource."""
    issues: list[str] = []
    relative = resource.get("relative_path", "")
    target = module_dir / relative
    if not is_within(module_dir, target):
        issues.append(f"chemin hors du module : {relative}")
        return issues

    if resource.get("availability") == "AVAILABLE":
        if not target.is_file():
            issues.append(f"fichier annoncé disponible mais absent : {relative}")
            return issues
        size = target.stat().st_size
        if size != resource.get("size_bytes"):
            issues.append(f"taille invalide pour {relative} : {size} != {resource.get('size_bytes')}")
        digest = sha256_file(target)
        if digest != resource.get("sha256"):
            issues.append(f"SHA-256 invalide pour {relative}")
    else:
        if target.exists():
            issues.append(f"fichier présent alors que la ressource est MISSING : {relative}")
    return issues


def publish_violations(
    module: dict[str, Any],
    metadata: dict[str, Any],
    report: dict[str, Any],
) -> list[str]:
    """Un module PUBLISHED exige PASS sur les trois axes, dans les métadonnées et le rapport."""
    problems: list[str] = []
    if module.get("status") != "PUBLISHED":
        return problems
    metadata_validation = metadata.get("validation", {})
    for axis in ("technical", "pedagogical", "linguistic"):
        if metadata_validation.get(axis) != "PASS":
            problems.append(f"métadonnées : axe {axis} != PASS")
        if report.get(axis, {}).get("status") != "PASS":
            problems.append(f"rapport : axe {axis} != PASS")
    return problems


def validation_record_problems(
    status: str | None,
    validated_by: str | None,
    validated_at: str | None,
) -> list[str]:
    problems: list[str] = []
    if status == "VERIFIED":
        if not validated_by:
            problems.append("VERIFIED sans réviseur")
        if not validated_at:
            problems.append("VERIFIED sans date")
    if status == "REJECTED" and not validated_by:
        problems.append("REJECTED sans réviseur")
    return problems


def technical_fixture_problems(
    lessons: dict[str, dict[str, Any]],
    module_assessments: list[dict[str, Any]],
) -> list[str]:
    """Une fixture technique ne doit jamais faire partie d'une évaluation."""
    fixture_ids: set[str] = set()
    for lesson in lessons.values():
        for exercise in lesson.get("exercises", []):
            if exercise.get("source_type") == "TECHNICAL_FIXTURE":
                fixture_ids.add(exercise["exercise_id"])

    problems: list[str] = []
    for lesson in lessons.values():
        assessment = lesson.get("assessment")
        if not assessment:
            continue
        for exercise_id in assessment.get("exercise_ids", []):
            if exercise_id in fixture_ids:
                problems.append(
                    f"{lesson['lesson_id']} : la fixture {exercise_id} est incluse dans l'évaluation formative"
                )
    for assessment in module_assessments:
        for exercise_id in assessment.get("exercise_ids", []):
            if exercise_id in fixture_ids:
                problems.append(
                    f"{assessment['assessment_id']} : la fixture {exercise_id} est incluse dans l'évaluation"
                )
    return problems


# ---------------------------------------------------------------------------
# Validation d'un module
# ---------------------------------------------------------------------------


class ModuleValidator:
    def __init__(
        self,
        content_root: Path,
        entry: dict[str, Any],
        schemas: SchemaSet,
        checks: Checks,
    ) -> None:
        self.content_root = content_root
        self.entry = entry
        self.schemas = schemas
        self.checks = checks
        self.module_dir = (content_root / entry["path"]).resolve()
        self.module: dict[str, Any] = {}
        self.metadata: dict[str, Any] = {}
        self.resources: list[dict[str, Any]] = []
        self.lessons: dict[str, dict[str, Any]] = {}
        self.exercises: dict[str, dict[str, Any]] = {}
        self.module_assessments: list[dict[str, Any]] = []
        self.source_references: dict[str, dict[str, Any]] = {}

    # -- chargement ---------------------------------------------------------

    def run(self) -> None:
        if not is_within(self.content_root, self.module_dir):
            self.checks.fail("MODULE_PATH_ESCAPE", f"chemin hors de la bibliothèque : {self.entry['path']}")
            return
        if not self.module_dir.is_dir():
            self.checks.fail("MODULE_DIRECTORY", f"dossier de module absent : {self.entry['path']}")
            return

        self.module = self._load_and_check("module.json", "module.schema.json", "MODULE_SCHEMA")
        if not self.module:
            return

        library_ok = (
            self.entry.get("module_id") == self.module.get("module_id")
            and self.entry.get("version") == self.module.get("version")
        )
        self.checks.add(
            "LIBRARY_ENTRY_MATCH",
            library_ok,
            "l'entrée library.json correspond au module.json",
        )

        self.metadata = self._load_and_check(
            self.module.get("metadata_path", "metadata.json"),
            "metadata.schema.json",
            "METADATA_SCHEMA",
        )
        if not self.metadata:
            return
        self._check_metadata()

        self._check_sequences()
        self._load_lessons()
        self._load_resources()
        self._load_assessments()
        self._load_source_references()
        self._check_source_references()
        self._check_counts()
        self._check_status_rules()
        self._check_linguistic_guard()
        self._check_validation_report()
        self._check_module_identity()

    def _load_and_check(self, relative: str, schema: str, code: str) -> dict[str, Any]:
        target = self.module_dir / relative
        if not is_within(self.module_dir, target):
            self.checks.fail(f"{code}_PATH", f"chemin hors du module : {relative}")
            return {}
        if not target.is_file():
            self.checks.fail(f"{code}_MISSING", f"fichier absent : {relative}")
            return {}
        try:
            obj = load_json(target)
        except json.JSONDecodeError as exc:
            self.checks.fail(f"{code}_JSON", f"JSON invalide dans {relative} : {exc}")
            return {}
        if not isinstance(obj, dict):
            self.checks.fail(f"{code}_TYPE", f"{relative} doit contenir un objet JSON")
            return {}
        errors = self.schemas.errors(obj, schema)
        self.checks.add(code, not errors, f"{relative} valide" if not errors else format_errors(errors), relative)
        if errors:
            print_errors(f"[{code}]", errors)
            return {}
        return obj

    # -- métadonnées --------------------------------------------------------

    def _check_metadata(self) -> None:
        self.checks.add(
            "METADATA_IDENTITY",
            self.metadata.get("module_id") == self.module.get("module_id")
            and self.metadata.get("version") == self.module.get("version"),
            "module_id et version cohérents entre module.json et metadata.json",
        )
        competency_ids = [item["competency_id"] for item in self.metadata.get("competencies", [])]
        self.competency_ids = set(competency_ids)
        self.checks.add(
            "COMPETENCY_IDS_UNIQUE",
            len(competency_ids) == len(self.competency_ids),
            "identifiants de compétences uniques",
        )
        objective_ids = [item["objective_id"] for item in self.metadata.get("general_objectives", [])]
        self.checks.add(
            "GENERAL_OBJECTIVE_IDS_UNIQUE",
            len(objective_ids) == len(set(objective_ids)),
            "identifiants d'objectifs généraux uniques",
        )
        unknown = {
            cid
            for objective in self.metadata.get("general_objectives", [])
            for cid in objective.get("competency_ids", [])
            if cid not in self.competency_ids
        }
        self.checks.add(
            "GENERAL_OBJECTIVE_COMPETENCIES",
            not unknown,
            "toutes les compétences des objectifs généraux existent" if not unknown else f"références inconnues : {sorted(unknown)}",
        )

    # -- séquences ----------------------------------------------------------

    def _check_sequences(self) -> None:
        module_lessons = self.module.get("lessons", [])
        lesson_ids = [lesson["lesson_id"] for lesson in module_lessons]
        self.checks.add(
            "MODULE_LESSON_IDS_UNIQUE",
            len(lesson_ids) == len(set(lesson_ids)),
            "identifiants de leçons uniques dans module.json",
        )
        orders = [lesson["order"] for lesson in module_lessons]
        self.checks.add(
            "MODULE_LESSON_ORDERS_UNIQUE",
            len(orders) == len(set(orders)),
            "ordres de leçons uniques dans module.json",
        )

        sequence_ids: list[str] = []
        sequence_orders: list[int] = []
        covered: dict[str, str] = {}
        for sequence in self.module.get("sequences", []):
            sequence_ids.append(sequence["sequence_id"])
            sequence_orders.append(sequence["order"])
            unknown = [lid for lid in sequence["lesson_ids"] if lid not in lesson_ids]
            if unknown:
                self.checks.fail(
                    "SEQUENCE_LESSON_REF",
                    f"{sequence['sequence_id']} référence des leçons inconnues : {unknown}",
                )
            for lid in sequence["lesson_ids"]:
                if lid in covered:
                    self.checks.fail(
                        "SEQUENCE_DUPLICATE_LESSON",
                        f"la leçon {lid} apparaît dans {covered[lid]} et {sequence['sequence_id']}",
                    )
                covered[lid] = sequence["sequence_id"]
            module_by_id = {lesson["lesson_id"]: lesson for lesson in module_lessons}
            expected_order = sorted(
                sequence["lesson_ids"],
                key=lambda lid: module_by_id.get(lid, {}).get("order", 10_000),
            )
            if sequence["lesson_ids"] != expected_order:
                self.checks.warn(
                    "SEQUENCE_ORDER",
                    f"{sequence['sequence_id']} n'ordonne pas ses leçons dans l'ordre du module",
                )

        self.checks.add(
            "SEQUENCE_IDS_UNIQUE",
            len(sequence_ids) == len(set(sequence_ids)),
            "identifiants de séquences uniques",
        )
        self.checks.add(
            "SEQUENCE_ORDERS_UNIQUE",
            len(sequence_orders) == len(set(sequence_orders)),
            "ordres de séquences uniques",
        )
        missing = [lid for lid in lesson_ids if lid not in covered]
        self.checks.add(
            "SEQUENCE_COVERAGE",
            not missing,
            "chaque leçon appartient à une séquence" if not missing else f"leçons sans séquence : {missing}",
        )
        for lesson in module_lessons:
            if covered.get(lesson["lesson_id"]) != lesson["sequence_id"]:
                self.checks.fail(
                    "LESSON_SEQUENCE_MISMATCH",
                    f"{lesson['lesson_id']} déclare {lesson['sequence_id']} mais est couverte par {covered.get(lesson['lesson_id'])}",
                )

    # -- leçons -------------------------------------------------------------

    def _load_lessons(self) -> None:
        module_lessons = {lesson["lesson_id"]: lesson for lesson in self.module.get("lessons", [])}
        expected_files: set[str] = set()
        objective_ids: list[str] = []
        activity_ids: list[str] = []
        block_ids: list[str] = []

        for lesson_id, ref in module_lessons.items():
            if ref["availability"] == "PLANNED":
                if ref.get("path") is not None:
                    self.checks.fail("PLANNED_LESSON_PATH", f"{lesson_id} est PLANNED mais possède un chemin")
                continue

            relative = ref.get("path") or ""
            target = self.module_dir / relative
            expected_files.add(target.name)
            if not is_within(self.module_dir, target):
                self.checks.fail("LESSON_PATH_ESCAPE", f"{lesson_id} : chemin hors du module ({relative})")
                continue
            if not target.is_file():
                self.checks.fail("LESSON_FILE_MISSING", f"{lesson_id} : fichier absent ({relative})")
                continue

            try:
                lesson = load_json(target)
            except json.JSONDecodeError as exc:
                self.checks.fail("LESSON_JSON", f"{lesson_id} : JSON invalide ({exc})")
                continue

            errors = self.schemas.errors(lesson, "lesson.schema.json")
            self.checks.add(
                f"LESSON_SCHEMA_{lesson_id}",
                not errors,
                f"{relative} valide" if not errors else format_errors(errors),
                relative,
            )
            if errors:
                print_errors(f"[LESSON {lesson_id}]", errors)
                continue

            self.lessons[lesson_id] = lesson
            self._check_lesson_identity(lesson, ref)
            objective_ids.extend(obj["objective_id"] for obj in lesson.get("objectives", []))
            activity_ids.extend(act["activity_id"] for act in lesson.get("activities", []))
            block_ids.extend(block["block_id"] for block in lesson.get("content", []))

            for exercise in lesson.get("exercises", []):
                exercise_id = exercise["exercise_id"]
                if exercise_id in self.exercises:
                    self.checks.fail(
                        "EXERCISE_ID_DUPLICATE",
                        f"{exercise_id} est défini dans plusieurs leçons",
                    )
                else:
                    self.exercises[exercise_id] = exercise

        actual_files = {path.name for path in (self.module_dir / "lessons").glob("*.json")} if (self.module_dir / "lessons").is_dir() else set()
        extra = sorted(actual_files - expected_files)
        self.checks.add(
            "LESSON_FILES_NO_EXTRA",
            not extra,
            "aucun fichier de leçon orphelin" if not extra else f"fichiers non référencés : {extra}",
        )
        self.checks.add(
            "LESSON_FILES_COMPLETE",
            {path for path in expected_files if path} <= actual_files,
            "toutes les leçons disponibles ont un fichier",
        )
        for label, values in (
            ("OBJECTIVE_IDS_UNIQUE", objective_ids),
            ("ACTIVITY_IDS_UNIQUE", activity_ids),
            ("BLOCK_IDS_UNIQUE", block_ids),
        ):
            self.checks.add(label, len(values) == len(set(values)), f"{label.lower().replace('_', ' ')}")

        self._check_competency_references()

        if self.module.get("module_id") == PILOT_MODULE:
            for lesson_id, ref in module_lessons.items():
                number = int(lesson_id.rsplit("-", 1)[1])
                if number <= 4 and ref["status"] != "DRAFT":
                    self.checks.fail(
                        "PILOT_DRAFT_ONLY",
                        f"{lesson_id} doit rester DRAFT dans le module pilote (statut {ref['status']})",
                    )
                if number >= 5 and (ref["availability"] != "PLANNED" or ref["status"] != "DRAFT"):
                    self.checks.fail(
                        "PILOT_PLANNED_ONLY",
                        f"{lesson_id} doit rester PLANNED/DRAFT (statut {ref['availability']}/{ref['status']})",
                    )

    def _check_lesson_identity(self, lesson: dict[str, Any], ref: dict[str, Any]) -> None:
        lesson_id = lesson["lesson_id"]
        mismatches = []
        if lesson["module_id"] != self.module["module_id"]:
            mismatches.append("module_id")
        if lesson["sequence_id"] != ref["sequence_id"]:
            mismatches.append("sequence_id")
        if lesson["order"] != ref["order"]:
            mismatches.append("order")
        if lesson["title"] != ref["title"]:
            mismatches.append("title")
        self.checks.add(
            "LESSON_IDENTITY",
            not mismatches,
            f"{lesson_id} cohérente avec module.json" if not mismatches else f"{lesson_id} : champs divergents {mismatches}",
        )

        if lesson.get("status") in ("VALIDATED", "PUBLISHED"):
            ok = self.metadata.get("validation", {}).get("linguistic") == "PASS"
            self.checks.add(
                "LESSON_VALIDATION_GATE",
                ok,
                f"{lesson_id} : validation linguistique requise pour {lesson['status']}",
            )
        if lesson.get("status") == "PUBLISHED":
            checks = self.metadata.get("validation", {})
            ok = all(checks.get(axis) == "PASS" for axis in ("technical", "pedagogical", "linguistic"))
            self.checks.add(
                "LESSON_PUBLISHED_GATE",
                ok and self.module.get("status") == "PUBLISHED",
                f"{lesson_id} : PUBLISHED exige les trois axes PASS et un module PUBLISHED",
            )

    def _check_competency_references(self) -> None:
        unknown: set[str] = set()
        for lesson in self.lessons.values():
            for cid in lesson.get("competency_ids", []):
                if cid not in self.competency_ids:
                    unknown.add(cid)
            for objective in lesson.get("objectives", []):
                for cid in objective.get("competency_ids", []):
                    if cid not in self.competency_ids:
                        unknown.add(cid)
            for exercise in lesson.get("exercises", []):
                for cid in exercise.get("competency_ids", []):
                    if cid not in self.competency_ids:
                        unknown.add(cid)
        self.checks.add(
            "COMPETENCY_REFERENCES",
            not unknown,
            "toutes les compétences référencées existent" if not unknown else f"compétences inconnues : {sorted(unknown)}",
        )

    # -- ressources ---------------------------------------------------------

    def _load_resources(self) -> None:
        manifest = self._load_and_check(
            self.module.get("resources_manifest", "resources/resources.json"),
            "resources-manifest.schema.json",
            "RESOURCES_SCHEMA",
        )
        if not manifest:
            return
        self.checks.add(
            "RESOURCES_MODULE_ID",
            manifest.get("module_id") == self.module.get("module_id"),
            "module_id du catalogue de ressources cohérent",
        )
        resources = manifest.get("resources", [])
        self.resources = resources
        ids = [resource["resource_id"] for resource in resources]
        self.checks.add(
            "RESOURCE_IDS_UNIQUE",
            len(ids) == len(set(ids)),
            "identifiants de ressources uniques",
        )
        resource_ids = set(ids)
        lesson_ids = {lesson["lesson_id"] for lesson in self.module.get("lessons", [])}

        referenced: set[str] = set()
        for lesson in self.lessons.values():
            referenced.update(lesson.get("resource_ids", []))
            for block in lesson.get("content", []):
                if block.get("resource_id"):
                    referenced.add(block["resource_id"])
            for activity in lesson.get("activities", []):
                referenced.update(activity.get("resource_ids", []))
                for action in activity.get("board_actions", []):
                    payload = action.get("payload", {})
                    if payload.get("resource_id"):
                        referenced.add(payload["resource_id"])
                    for choice in payload.get("choices", []):
                        if choice.get("resource_id"):
                            referenced.add(choice["resource_id"])
            for exercise in lesson.get("exercises", []):
                referenced.update(exercise.get("resource_ids", []))
                for choice in exercise.get("choices", []):
                    if choice.get("resource_id"):
                        referenced.add(choice["resource_id"])
            remediation = lesson.get("remediation") or {}
            referenced.update(remediation.get("resource_ids", []))

        unknown_refs = sorted(referenced - resource_ids)
        self.checks.add(
            "RESOURCE_REFERENCES",
            not unknown_refs,
            "toutes les ressources référencées existent" if not unknown_refs else f"ressources inconnues : {unknown_refs}",
        )
        orphan = sorted(resource_ids - referenced)
        self.checks.add(
            "RESOURCE_ORPHANS",
            not orphan,
            "aucune ressource orpheline" if not orphan else f"ressources non référencées : {orphan}",
            warning=bool(orphan),
        )

        for resource in resources:
            rid = resource["resource_id"]
            if resource["module_id"] != self.module["module_id"]:
                self.checks.fail("RESOURCE_MODULE_ID", f"{rid} : module_id incohérent")
            bad_lessons = [lid for lid in resource.get("lesson_ids", []) if lid not in lesson_ids]
            if bad_lessons:
                self.checks.fail("RESOURCE_LESSON_REF", f"{rid} : leçons inconnues {bad_lessons}")
            if resource.get("source_type") == "TTS_DEMO" and resource.get("language") != "fr":
                self.checks.fail(
                    "RESOURCE_TTS_LANGUAGE",
                    f"{rid} : une démo TTS doit être en français et ne jamais simuler le kirundi",
                )
            issues = verify_resource_file(self.module_dir, resource)
            if resource.get("availability") == "AVAILABLE":
                ok_message = f"{rid} : fichier et empreinte valides"
            else:
                ok_message = f"{rid} : absence correctement déclarée"
            self.checks.add(
                "RESOURCE_INTEGRITY",
                not issues,
                ok_message if not issues else f"{rid} : {' ; '.join(issues)}",
            )

    # -- évaluations --------------------------------------------------------

    def _load_assessments(self) -> None:
        manifest = self._load_and_check(
            self.module.get("assessments_manifest", "assessments/assessments.json"),
            "assessments-manifest.schema.json",
            "ASSESSMENTS_SCHEMA",
        )
        if not manifest:
            return
        self.checks.add(
            "ASSESSMENTS_MODULE_ID",
            manifest.get("module_id") == self.module.get("module_id"),
            "module_id du catalogue d'évaluations cohérent",
        )
        assessments = manifest.get("assessments", [])
        self.module_assessments = assessments
        ids = [assessment["assessment_id"] for assessment in assessments]
        self.checks.add(
            "ASSESSMENT_IDS_UNIQUE",
            len(ids) == len(set(ids)),
            "identifiants d'évaluations uniques",
        )
        lesson_ids = {lesson["lesson_id"] for lesson in self.module.get("lessons", [])}
        for assessment in assessments:
            aid = assessment["assessment_id"]
            unknown_lessons = [lid for lid in assessment.get("lesson_ids", []) if lid not in lesson_ids]
            if unknown_lessons:
                self.checks.fail("ASSESSMENT_LESSON_REF", f"{aid} : leçons inconnues {unknown_lessons}")
            unknown_exercises = [eid for eid in assessment.get("exercise_ids", []) if eid not in self.exercises]
            if unknown_exercises:
                self.checks.fail("ASSESSMENT_EXERCISE_REF", f"{aid} : exercices inconnus {unknown_exercises}")
            unknown_competencies = [cid for cid in assessment.get("competency_ids", []) if cid not in self.competency_ids]
            if unknown_competencies:
                self.checks.fail("ASSESSMENT_COMPETENCY_REF", f"{aid} : compétences inconnues {unknown_competencies}")
            if assessment.get("availability") == "PLANNED" and assessment.get("exercise_ids"):
                self.checks.fail("PLANNED_ASSESSMENT_EXERCISES", f"{aid} : une évaluation planifiée ne doit référencer aucun exercice")

        for lesson in self.lessons.values():
            assessment = lesson.get("assessment")
            if not assessment:
                continue
            lesson_exercise_ids = {exercise["exercise_id"] for exercise in lesson.get("exercises", [])}
            unknown = [eid for eid in assessment.get("exercise_ids", []) if eid not in lesson_exercise_ids]
            if unknown:
                self.checks.fail(
                    "FORMATIVE_EXERCISE_REF",
                    f"{lesson['lesson_id']} : exercices formatifs inconnus {unknown}",
                )

        problems = technical_fixture_problems(self.lessons, assessments)
        self.checks.add(
            "TECHNICAL_FIXTURE_EXCLUDED",
            not problems,
            "aucune fixture technique dans une évaluation" if not problems else " ; ".join(problems),
        )

    # -- provenance ---------------------------------------------------------

    def _load_source_references(self) -> None:
        relative = self.module.get("source_references_manifest")
        if not relative:
            return
        manifest = self._load_and_check(
            relative,
            "source-references-manifest.schema.json",
            "SOURCE_REFERENCES_SCHEMA",
        )
        if not manifest:
            return
        self.checks.add(
            "SOURCE_REFERENCES_MODULE_ID",
            manifest.get("module_id") == self.module.get("module_id"),
            "module_id du catalogue de provenance cohérent",
        )
        references = manifest.get("references", [])
        ids = [item["reference_id"] for item in references]
        self.checks.add(
            "SOURCE_REFERENCE_IDS_UNIQUE",
            len(ids) == len(set(ids)),
            "identifiants de références de provenance uniques",
        )
        self.source_references = {item["reference_id"]: item for item in references}
        for reference in references:
            rid = reference["reference_id"]
            start = reference.get("page_start")
            end = reference.get("page_end")
            self.checks.add(
                "SOURCE_REFERENCE_PAGES",
                start is None or (start >= 1 and (end is None or end >= start)),
                f"{rid} : plage de pages cohérente",
            )
            confidence = reference.get("confidence")
            self.checks.add(
                "SOURCE_REFERENCE_CONFIDENCE",
                confidence is None or 0 <= confidence <= 1,
                f"{rid} : confiance absente ou comprise entre 0 et 1",
            )
            verification = validation_record_problems(
                reference.get("validation_status"),
                reference.get("validated_by"),
                reference.get("validated_at"),
            )
            self.checks.add(
                "SOURCE_REFERENCE_VALIDATION_FIELDS",
                not verification,
                f"{rid} : champs de validation cohérents" if not verification else f"{rid} : {' ; '.join(verification)}",
            )
            links = reference.get("content_links", [])
            keys = [(link["content_type"], link["content_id"]) for link in links]
            self.checks.add(
                "SOURCE_REFERENCE_CONTENT_LINKS",
                len(keys) == len(set(keys)),
                f"{rid} : liens de contenu uniques",
            )

    def _check_source_references(self) -> None:
        owners = self._source_reference_owners()
        referenced = {rid for _, refs, _ in owners for rid in refs}
        if not self.source_references and not referenced:
            self.checks.add(
                "SOURCE_REFERENCE_RESOLVE",
                True,
                "aucune référence de provenance déclarée",
            )
            return
        unknown = referenced - set(self.source_references)
        self.checks.add(
            "SOURCE_REFERENCE_RESOLVE",
            not unknown,
            "toutes les références de provenance existent" if not unknown else f"références inconnues : {sorted(unknown)}",
        )
        pending_on_published: list[str] = []
        for status, refs, label in owners:
            if status != "PUBLISHED":
                continue
            for rid in refs:
                reference = self.source_references.get(rid)
                if reference is None or reference.get("validation_status") != "VERIFIED":
                    pending_on_published.append(f"{label}:{rid}")
        self.checks.add(
            "SOURCE_REFERENCE_PUBLISH_GATE",
            not pending_on_published,
            "les contenus publiés possèdent une provenance vérifiée"
            if not pending_on_published
            else f"provenance non vérifiée sur du contenu publié : {sorted(pending_on_published)}",
        )
        orphans = set(self.source_references) - referenced
        self.checks.add(
            "SOURCE_REFERENCE_ORPHANS",
            not orphans,
            "aucune référence de provenance orpheline" if not orphans else f"références non référencées : {sorted(orphans)}",
            warning=bool(orphans),
        )

    def _source_reference_owners(self) -> list[tuple[str | None, list[str], str]]:
        owners: list[tuple[str | None, list[str], str]] = []

        def add(status: str | None, refs: list[str], label: str) -> None:
            if refs:
                owners.append((status, refs, label))

        for competency in self.metadata.get("competencies", []):
            add(competency.get("status"), competency.get("source_reference_ids", []), competency["competency_id"])
        for objective in self.metadata.get("general_objectives", []):
            add(objective.get("status"), objective.get("source_reference_ids", []), objective["objective_id"])
        for prerequisite in self.metadata.get("prerequisites", []):
            add(prerequisite.get("status"), prerequisite.get("source_reference_ids", []), prerequisite["prerequisite_id"])
        for lesson in self.lessons.values():
            add(lesson.get("status"), lesson.get("source_reference_ids", []), lesson["lesson_id"])
            for objective in lesson.get("objectives", []):
                add(objective.get("status"), objective.get("source_reference_ids", []), objective["objective_id"])
            for prerequisite in lesson.get("prerequisites", []):
                add(prerequisite.get("status"), prerequisite.get("source_reference_ids", []), prerequisite["prerequisite_id"])
            for block in lesson.get("content", []):
                add(block.get("status"), block.get("source_reference_ids", []), block["block_id"])
            for activity in lesson.get("activities", []):
                add(activity.get("status"), activity.get("source_reference_ids", []), activity["activity_id"])
            for exercise in lesson.get("exercises", []):
                add(exercise.get("status"), exercise.get("source_reference_ids", []), exercise["exercise_id"])
            assessment = lesson.get("assessment")
            if assessment:
                add(assessment.get("status"), assessment.get("source_reference_ids", []), assessment["assessment_id"])
            remediation = lesson.get("remediation")
            if remediation:
                add(remediation.get("status"), remediation.get("source_reference_ids", []), f"{lesson['lesson_id']}-REMEDIATION")
        for assessment in self.module_assessments:
            add(assessment.get("status"), assessment.get("source_reference_ids", []), assessment["assessment_id"])
        for resource in self.resources:
            add(resource.get("status"), resource.get("source_reference_ids", []), resource["resource_id"])
        return owners

    # -- compteurs et statuts ----------------------------------------------

    def _check_counts(self) -> None:
        module_lessons = self.module.get("lessons", [])
        available = sum(1 for lesson in module_lessons if lesson["availability"] == "AVAILABLE")
        planned = sum(1 for lesson in module_lessons if lesson["availability"] == "PLANNED")
        expected = {
            "lessons_total": len(module_lessons),
            "lessons_available": available,
            "lessons_planned": planned,
            "resources": len(self.resources),
            "exercises": len(self.exercises),
            "assessments": len(self.module_assessments),
        }
        actual = self.module.get("counts", {})
        mismatches = {
            key: (actual.get(key), value) for key, value in expected.items() if actual.get(key) != value
        }
        self.checks.add(
            "MODULE_COUNTS",
            not mismatches,
            "compteurs cohérents" if not mismatches else f"écarts (déclaré, réel) : {mismatches}",
        )

    def _check_status_rules(self) -> None:
        status = self.module.get("status")
        validation = self.metadata.get("validation", {})
        if status == "PUBLISHED":
            ok = all(validation.get(axis) == "PASS" for axis in ("technical", "pedagogical", "linguistic"))
            self.checks.add(
                "MODULE_PUBLISHED_GATE",
                ok,
                "PUBLISHED exige PASS sur les trois axes de validation",
            )
        elif status in ("VALIDATED", "REVIEW"):
            self.checks.add(
                "MODULE_REVIEW_GATE",
                validation.get("technical") == "PASS",
                "REVIEW/VALIDATED exige une validation technique PASS",
            )

        published_lessons = [lid for lid, lesson in self.lessons.items() if lesson.get("status") == "PUBLISHED"]
        if published_lessons and status != "PUBLISHED":
            self.checks.fail(
                "MODULE_STATUS_LESSONS",
                f"des leçons sont PUBLISHED dans un module {status} : {published_lessons}",
            )

        technical_fixtures = [
            exercise_id
            for exercise_id, exercise in self.exercises.items()
            if exercise.get("source_type") == "TECHNICAL_FIXTURE"
        ]
        self.checks.add(
            "TECHNICAL_FIXTURE_STATUS",
            all(self.exercises[eid].get("status") != "PUBLISHED" for eid in technical_fixtures),
            "les fixtures techniques ne sont jamais PUBLISHED",
        )

    def _check_linguistic_guard(self) -> None:
        offenders: list[str] = []
        board_warnings: list[str] = []
        for lesson in self.lessons.values():
            if lesson.get("status") != "DRAFT":
                continue
            for block in lesson.get("content", []):
                if block.get("type") in LINGUISTIC_BLOCK_TYPES and block.get("text"):
                    offenders.append(f"{lesson['lesson_id']}/{block['block_id']}")
            for activity in lesson.get("activities", []):
                notes = " ".join(
                    [
                        activity.get("teacher_notes") or "",
                        " ".join(lesson.get("metadata", {}).get("validation_notes", [])),
                    ]
                ).lower()
                labeled_demo = any(word in notes for word in ("technique", "démonstration", "demonstration"))
                for action in activity.get("board_actions", []):
                    if action.get("action") in LINGUISTIC_BOARD_ACTIONS and not labeled_demo:
                        board_warnings.append(f"{lesson['lesson_id']}/{activity['activity_id']}:{action['action']}")
        self.checks.add(
            "DRAFT_NO_LINGUISTIC_BLOCKS",
            not offenders,
            "aucun bloc linguistique renseigné dans une leçon DRAFT" if not offenders else f"blocs à retirer : {offenders}",
        )
        self.checks.add(
            "DRAFT_BOARD_LINGUISTIC_WARNING",
            not board_warnings,
            "aucune action de tableau linguistique dans une leçon DRAFT"
            if not board_warnings
            else f"actions à étiqueter comme démonstration technique : {board_warnings}",
            warning=bool(board_warnings),
        )

    def _check_validation_report(self) -> None:
        report = self._load_and_check(
            self.module.get("validation_report_path", "validation/validation-report.json"),
            "validation-report.schema.json",
            "VALIDATION_REPORT_SCHEMA",
        )
        if not report:
            return
        self.report = report
        self.checks.add(
            "VALIDATION_REPORT_IDENTITY",
            report.get("module_id") == self.module.get("module_id")
            and report.get("module_version") == self.module.get("version"),
            "module_id et version du rapport cohérents",
        )
        problems = publish_violations(self.module, self.metadata, report)
        self.checks.add(
            "VALIDATION_PUBLISH_GATE",
            not problems,
            "les axes du rapport autorisent le statut" if not problems else " ; ".join(problems),
        )
        metadata_validation = self.metadata.get("validation", {})
        for axis in ("technical", "pedagogical", "linguistic"):
            metadata_status = metadata_validation.get(axis)
            report_status = report.get(axis, {}).get("status")
            self.checks.add(
                "METADATA_REPORT_CONSISTENCY",
                metadata_status == report_status,
                f"axe {axis} cohérent entre metadata.json ({metadata_status}) et le rapport ({report_status})",
            )
        reviewers = {author.get("role") for author in self.metadata.get("authors", [])}
        if report.get("pedagogical", {}).get("status") == "PASS" and "PEDAGOGICAL_REVIEWER" not in reviewers:
            self.checks.fail(
                "PEDAGOGICAL_REVIEWER_REQUIRED",
                "un axe pédagogique PASS exige au moins un auteur PEDAGOGICAL_REVIEWER",
            )
        if report.get("linguistic", {}).get("status") == "PASS" and "LINGUISTIC_REVIEWER" not in reviewers:
            self.checks.fail(
                "LINGUISTIC_REVIEWER_REQUIRED",
                "un axe linguistique PASS exige au moins un auteur LINGUISTIC_REVIEWER",
            )

    def _check_module_identity(self) -> None:
        country = self.module.get("country", "")
        grade = self.module.get("grade", "")
        subject = self.module.get("subject", "")
        module_id = self.module.get("module_id", "")
        expected_prefix = f"{country}-{grade}-{subject}-"
        self.checks.add(
            "MODULE_IDENTITY",
            country == "BI"
            and bool(grade)
            and bool(subject)
            and module_id.startswith(expected_prefix),
            "identité géographique et pédagogique cohérente",
        )
        self.checks.add(
            "MODULE_VERSION",
            isinstance(self.module.get("version"), str) and self.module["version"].count(".") == 2,
            "version sémantique présente",
        )


# ---------------------------------------------------------------------------
# Rapport
# ---------------------------------------------------------------------------


def build_report(module: dict[str, Any], checks: Checks, module_dir: Path) -> dict[str, Any]:
    report_path = module_dir / module.get("validation_report_path", "validation/validation-report.json")
    previous: dict[str, Any] = {}
    if report_path.is_file():
        try:
            previous = load_json(report_path)
        except json.JSONDecodeError:
            previous = {}

    fallback = {
        "status": "PENDING",
        "checks": [
            {
                "code": "HUMAN_REVIEW_REQUIRED",
                "status": "PENDING",
                "message": "Revue humaine non effectuée.",
                "path": None,
            }
        ],
    }
    technical_status = "FAIL" if checks.failures else "PASS"
    pedagogical = previous.get("pedagogical") or fallback
    linguistic = previous.get("linguistic") or fallback
    summary = (
        f"Validation technique : {technical_status} "
        f"({sum(1 for c in checks.items if c.status == 'PASS')} PASS, "
        f"{len(checks.failures)} FAIL, {len(checks.warnings)} WARN). "
        f"Validation pédagogique : {pedagogical.get('status', 'PENDING')}. "
        f"Validation linguistique : {linguistic.get('status', 'PENDING')}."
    )
    return {
        "schema_version": "1.0",
        "module_id": module["module_id"],
        "module_version": module["version"],
        "generated_at": now_utc(),
        "generator": GENERATOR,
        "technical": {
            "status": technical_status,
            "checks": checks.as_dicts(),
        },
        "pedagogical": pedagogical,
        "linguistic": linguistic,
        "summary": summary,
    }


# ---------------------------------------------------------------------------
# Auto-test
# ---------------------------------------------------------------------------


def run_self_test(schemas: SchemaSet, content_root: Path) -> int:
    print("MWALIMU — auto-test des schémas et des règles")
    module_dir = content_root / "modules/BI/G1/KIR/BI-G1-KIR-001"
    results: list[bool] = []

    def expect(name: str, errors: list[Any], should_fail: bool) -> None:
        ok = bool(errors) == should_fail
        results.append(ok)
        state = "PASS" if ok else "FAIL"
        print(f"[{state}] {name} ({len(errors)} erreur(s) de schéma)")
        if not ok:
            print_errors("  ", errors)

    lesson1 = load_json(module_dir / "lessons/KIR-G1-001.json")
    lesson2 = load_json(module_dir / "lessons/KIR-G1-002.json")
    lesson3 = load_json(module_dir / "lessons/KIR-G1-003.json")
    resources = load_json(module_dir / "resources/resources.json")

    expect("leçon valide acceptée", schemas.errors(lesson1, "lesson.schema.json"), False)

    bad_id = copy.deepcopy(lesson1)
    bad_id["lesson_id"] = "KIR-G1-1"
    expect("identifiant de leçon invalide rejeté", schemas.errors(bad_id, "lesson.schema.json"), True)

    traversal = copy.deepcopy(lesson1)
    traversal["activities"][0]["board_actions"] = [
        {"action": "SHOW_IMAGE", "payload": {"resource_id": "../../etc/passwd"}}
    ]
    expect("chemin de ressource avec .. rejeté", schemas.errors(traversal, "lesson.schema.json"), True)

    missing_key = copy.deepcopy(lesson2)
    missing_key["exercises"][0]["correct_choice_ids"] = []
    expect("exercice déterministe sans clé rejeté", schemas.errors(missing_key, "lesson.schema.json"), True)

    fixture_published = copy.deepcopy(lesson3)
    fixture_published["exercises"][0]["status"] = "PUBLISHED"
    expect("fixture technique PUBLISHED rejetée", schemas.errors(fixture_published, "lesson.schema.json"), True)

    invalid_dir = schemas.schema_dir / "examples/invalid"
    valid_dir = schemas.schema_dir / "examples/valid"

    expect(
        "manifeste de paquet avec chemin .. rejeté",
        schemas.errors(load_json(invalid_dir / "package.path-traversal.json"), "package-manifest.schema.json"),
        True,
    )
    expect(
        "exercice sans clé de réponse rejeté (fixture)",
        schemas.errors(load_json(invalid_dir / "exercise.missing-answer-key.json"), "exercise.schema.json"),
        True,
    )
    expect(
        "fixture technique publiée rejetée (fixture)",
        schemas.errors(
            load_json(invalid_dir / "exercise.technical-fixture-published.json"),
            "exercise.schema.json",
        ),
        True,
    )
    expect(
        "ressource manquante valide acceptée",
        schemas.errors(load_json(valid_dir / "resource.missing.json"), "resource.schema.json"),
        False,
    )
    expect(
        "exercice oral valide accepté",
        schemas.errors(load_json(valid_dir / "exercise.oral-response.json"), "exercise.schema.json"),
        False,
    )
    expect(
        "document source valide accepté",
        schemas.errors(load_json(valid_dir / "document.curriculum.json"), "document.schema.json"),
        False,
    )
    expect(
        "référence de provenance en attente acceptée",
        schemas.errors(load_json(valid_dir / "source-reference.pending.json"), "source-reference.schema.json"),
        False,
    )
    expect(
        "proposition d'extraction en attente acceptée",
        schemas.errors(load_json(valid_dir / "extraction-proposal.pending.json"), "extraction-proposal.schema.json"),
        False,
    )
    expect(
        "enregistrement de validation partielle accepté",
        schemas.errors(load_json(valid_dir / "validation-record.pending.json"), "validation-record.schema.json"),
        False,
    )
    expect(
        "travail de traitement terminé accepté",
        schemas.errors(load_json(valid_dir / "ingestion-job.completed.json"), "ingestion-job.schema.json"),
        False,
    )
    expect(
        "document extrait valide accepté",
        schemas.errors(load_json(valid_dir / "extracted-document.pdf.json"), "extracted-document.schema.json"),
        False,
    )
    expect(
        "référence VERIFIED sans réviseur rejetée",
        schemas.errors(
            load_json(invalid_dir / "source-reference.verified-without-reviewer.json"),
            "source-reference.schema.json",
        ),
        True,
    )
    expect(
        "proposition approuvée sans revue rejetée",
        schemas.errors(
            load_json(invalid_dir / "extraction-proposal.approved-without-review.json"),
            "extraction-proposal.schema.json",
        ),
        True,
    )
    expect(
        "document archivé sans date rejeté",
        schemas.errors(load_json(invalid_dir / "document.archived-without-date.json"), "document.schema.json"),
        True,
    )
    verified_fields = validation_record_problems("VERIFIED", None, None)
    results.append(bool(verified_fields))
    print(
        f"[{'PASS' if verified_fields else 'FAIL'}] provenance VERIFIED sans réviseur/date détectée "
        f"({len(verified_fields)} problème(s))"
    )
    rejected_fields = validation_record_problems("REJECTED", None, None)
    results.append(bool(rejected_fields))
    print(
        f"[{'PASS' if rejected_fields else 'FAIL'}] provenance REJECTED sans réviseur détectée "
        f"({len(rejected_fields)} problème(s))"
    )

    tampered = copy.deepcopy(resources["resources"][8])
    tampered["sha256"] = "0" * 64
    issues = verify_resource_file(module_dir, tampered)
    results.append(bool(issues))
    print(f"[{'PASS' if issues else 'FAIL'}] empreinte de ressource modifiée détectée ({len(issues)} problème(s))")

    published = copy.deepcopy(load_json(module_dir / "module.json"))
    published["status"] = "PUBLISHED"
    metadata = load_json(module_dir / "metadata.json")
    report = load_json(module_dir / "validation/validation-report.json")
    violations = publish_violations(published, metadata, report)
    results.append(bool(violations))
    print(f"[{'PASS' if violations else 'FAIL'}] publication sans trois axes PASS refusée ({len(violations)} problème(s))")

    lessons = {lesson["lesson_id"]: lesson for lesson in (lesson1, lesson2, lesson3)}
    fixture_in_assessment = copy.deepcopy(lesson3)
    fixture_in_assessment["assessment"]["exercise_ids"].append("EX-KIR-G1-003-01")
    lessons["KIR-G1-003"] = fixture_in_assessment
    problems = technical_fixture_problems(lessons, [])
    results.append(bool(problems))
    print(f"[{'PASS' if problems else 'FAIL'}] fixture technique dans une évaluation détectée ({len(problems)} problème(s))")

    total = len(results)
    passed = sum(1 for result in results if result)
    print(f"\nAuto-test : {passed}/{total} cas conformes")
    return 0 if passed == total else 1


# ---------------------------------------------------------------------------
# Entrée principale
# ---------------------------------------------------------------------------


def main() -> int:
    parser = argparse.ArgumentParser(description="Valide le contenu éducatif MWALIMU hors ligne.")
    parser.add_argument("--content-dir", type=Path, default=DEFAULT_CONTENT, help="racine des assets education")
    parser.add_argument("--schemas-dir", type=Path, default=DEFAULT_SCHEMAS, help="dossier des schémas JSON")
    parser.add_argument("--write-report", action="store_true", help="met à jour le rapport technique du module")
    parser.add_argument("--self-test", action="store_true", help="vérifie que les schémas rejettent les cas invalides")
    parser.add_argument("--quiet", action="store_true", help="n'affiche que les échecs et le résumé")
    args = parser.parse_args()

    try:
        schemas = SchemaSet(args.schemas_dir)
    except ValueError as exc:
        print(f"ERREUR : {exc}", file=sys.stderr)
        return 2

    content_root = args.content_dir.resolve()
    if args.self_test:
        return run_self_test(schemas, content_root)

    print(f"MWALIMU — validation du contenu ({len(schemas.schemas)} schémas)")
    library_path = content_root / "library.json"
    if not library_path.is_file():
        print(f"ERREUR : {library_path} absent", file=sys.stderr)
        return 2
    try:
        library = load_json(library_path)
    except json.JSONDecodeError as exc:
        print(f"ERREUR : library.json invalide ({exc})", file=sys.stderr)
        return 2

    library_errors = schemas.errors(library, "library.schema.json")
    if library_errors:
        print("ERREUR : library.json invalide")
        print_errors("[library]", library_errors)
        return 1

    module_ids = [module["module_id"] for module in library.get("modules", [])]
    if len(module_ids) != len(set(module_ids)):
        print("ERREUR : identifiants de modules dupliqués dans library.json", file=sys.stderr)
        return 1

    all_ok = True
    for entry in library.get("modules", []):
        checks = Checks()
        validator = ModuleValidator(content_root, entry, schemas, checks)
        validator.run()
        print(f"\nModule {entry['module_id']} ({entry.get('version', '?')}) — {entry['path']}")
        for check in checks.items:
            if args.quiet and check.status == "PASS":
                continue
            path = f" [{check.path}]" if check.path else ""
            print(f"  [{check.status}] {check.code}{path} — {check.message}")
        passed = sum(1 for check in checks.items if check.status == "PASS")
        print(
            f"  → technique : {'PASS' if not checks.failures else 'FAIL'} "
            f"({passed} PASS, {len(checks.failures)} FAIL, {len(checks.warnings)} WARN)"
        )
        if checks.failures:
            all_ok = False

        if validator.module:
            report = build_report(validator.module, checks, validator.module_dir)
            report_errors = schemas.errors(report, "validation-report.schema.json")
            if report_errors:
                print("  [FAIL] RAPPORT_GENERE — le rapport produit ne respecte pas son schéma")
                print_errors("[report]", report_errors)
                all_ok = False
            elif args.write_report:
                report_path = validator.module_dir / validator.module.get(
                    "validation_report_path", "validation/validation-report.json"
                )
                report_path.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
                print(f"  → rapport technique écrit : {report_path.relative_to(REPO_ROOT)}")

    print(f"\nRésultat global : {'PASS' if all_ok else 'FAIL'}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())

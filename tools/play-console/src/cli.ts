import fs from "node:fs";
import path from "node:path";
import { google, androidpublisher_v3 } from "googleapis";

const DEFAULT_PACKAGE = "com.seally.kinety";
const DEFAULT_KEY_FILE = path.resolve(
  import.meta.dir,
  "../../../play-service-account.json"
);

const PACKAGE_NAME = process.env.PLAY_PACKAGE_NAME || DEFAULT_PACKAGE;
const KEY_FILE = process.env.PLAY_SERVICE_ACCOUNT || DEFAULT_KEY_FILE;

type Args = {
  command: string;
  flags: Record<string, string | boolean>;
};

function parseArgs(argv: string[]): Args {
  const [command = "help", ...rest] = argv;
  const flags: Record<string, string | boolean> = {};
  for (let i = 0; i < rest.length; i++) {
    const token = rest[i];
    if (token.startsWith("--")) {
      const key = token.slice(2);
      const next = rest[i + 1];
      if (!next || next.startsWith("--")) {
        flags[key] = true;
      } else {
        flags[key] = next;
        i++;
      }
    }
  }
  return { command, flags };
}

function getStringFlag(
  flags: Record<string, string | boolean>,
  key: string,
  required = false
): string | undefined {
  const val = flags[key];
  if (typeof val === "string" && val.length > 0) return val;
  if (required) {
    throw new Error(`Falta el parámetro obligatorio: --${key}`);
  }
  return undefined;
}

function createPublisher(): androidpublisher_v3.Androidpublisher {
  if (!fs.existsSync(KEY_FILE)) {
    throw new Error(
      `No se encontró el archivo de credenciales en: ${KEY_FILE}`
    );
  }
  const auth = new google.auth.GoogleAuth({
    keyFile: KEY_FILE,
    scopes: ["https://www.googleapis.com/auth/androidpublisher"],
  });
  return google.androidpublisher({ version: "v3", auth });
}

async function withEdit<T>(
  publisher: androidpublisher_v3.Androidpublisher,
  commit: boolean,
  fn: (editId: string) => Promise<T>
): Promise<T> {
  const insertRes = await publisher.edits.insert({
    packageName: PACKAGE_NAME,
  });
  const editId = insertRes.data.id;
  if (!editId) {
    throw new Error("No se pudo crear un edit en Google Play Console.");
  }

  try {
    const result = await fn(editId);
    if (commit) {
      await publisher.edits.commit({
        packageName: PACKAGE_NAME,
        editId,
      });
    } else {
      await publisher.edits
        .delete({ packageName: PACKAGE_NAME, editId })
        .catch(() => {});
    }
    return result;
  } catch (err) {
    await publisher.edits
      .delete({ packageName: PACKAGE_NAME, editId })
      .catch(() => {});
    throw err;
  }
}

function printJson(data: unknown) {
  console.log(JSON.stringify(data, null, 2));
}

async function cmdStatus(publisher: androidpublisher_v3.Androidpublisher) {
  const result = await withEdit(publisher, false, async (editId) => {
    const [detailsRes, tracksRes, listingsRes, bundlesRes] = await Promise.all([
      publisher.edits.details.get({ packageName: PACKAGE_NAME, editId }),
      publisher.edits.tracks.list({ packageName: PACKAGE_NAME, editId }),
      publisher.edits.listings.list({ packageName: PACKAGE_NAME, editId }),
      publisher.edits.bundles.list({ packageName: PACKAGE_NAME, editId }),
    ]);

    return {
      packageName: PACKAGE_NAME,
      details: detailsRes.data,
      tracks: tracksRes.data.tracks ?? [],
      listings: (listingsRes.data.listings ?? []).map((l) => ({
        language: l.language,
        title: l.title,
        shortDescription: l.shortDescription,
        fullDescriptionLength: l.fullDescription?.length ?? 0,
        video: l.video ?? null,
      })),
      bundlesCount: bundlesRes.data.bundles?.length ?? 0,
      bundles: bundlesRes.data.bundles ?? [],
    };
  });

  printJson(result);
}

async function cmdTracks(publisher: androidpublisher_v3.Androidpublisher) {
  const tracks = await withEdit(publisher, false, async (editId) => {
    const res = await publisher.edits.tracks.list({
      packageName: PACKAGE_NAME,
      editId,
    });
    return res.data.tracks ?? [];
  });
  printJson(tracks);
}

async function cmdDetails(publisher: androidpublisher_v3.Androidpublisher) {
  const details = await withEdit(publisher, false, async (editId) => {
    const res = await publisher.edits.details.get({
      packageName: PACKAGE_NAME,
      editId,
    });
    return res.data;
  });
  printJson(details);
}

async function cmdDetailsSet(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const updated = await withEdit(publisher, true, async (editId) => {
    const current = (
      await publisher.edits.details.get({ packageName: PACKAGE_NAME, editId })
    ).data;

    const requestBody: androidpublisher_v3.Schema$AppDetails = {
      defaultLanguage:
        getStringFlag(flags, "default-lang") ?? current.defaultLanguage,
      contactEmail: getStringFlag(flags, "email") ?? current.contactEmail,
      contactPhone: getStringFlag(flags, "phone") ?? current.contactPhone,
      contactWebsite: getStringFlag(flags, "website") ?? current.contactWebsite,
    };

    const res = await publisher.edits.details.update({
      packageName: PACKAGE_NAME,
      editId,
      requestBody,
    });
    return res.data;
  });
  printJson({ updated });
}

async function cmdListings(publisher: androidpublisher_v3.Androidpublisher) {
  const listings = await withEdit(publisher, false, async (editId) => {
    const res = await publisher.edits.listings.list({
      packageName: PACKAGE_NAME,
      editId,
    });
    return res.data.listings ?? [];
  });
  printJson(listings);
}

async function cmdListingsSet(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const language = getStringFlag(flags, "lang", true)!;
  const updated = await withEdit(publisher, true, async (editId) => {
    let current: androidpublisher_v3.Schema$Listing = {};
    try {
      current = (
        await publisher.edits.listings.get({
          packageName: PACKAGE_NAME,
          editId,
          language,
        })
      ).data;
    } catch {
      // New language listing
    }

    const fullFile = getStringFlag(flags, "full-file");
    const fullDescription = fullFile
      ? fs.readFileSync(fullFile, "utf8")
      : getStringFlag(flags, "full") ?? current.fullDescription;

    const requestBody: androidpublisher_v3.Schema$Listing = {
      language,
      title: getStringFlag(flags, "title") ?? current.title,
      shortDescription:
        getStringFlag(flags, "short") ?? current.shortDescription,
      fullDescription,
      video: getStringFlag(flags, "video") ?? current.video,
    };

    const res = await publisher.edits.listings.update({
      packageName: PACKAGE_NAME,
      editId,
      language,
      requestBody,
    });
    return res.data;
  });
  printJson({ updated });
}

async function cmdImages(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const language = getStringFlag(flags, "lang", true)!;
  const imageType = getStringFlag(flags, "type", true)!;

  const images = await withEdit(publisher, false, async (editId) => {
    const res = await publisher.edits.images.list({
      packageName: PACKAGE_NAME,
      editId,
      language,
      imageType,
    });
    return res.data.images ?? [];
  });
  printJson(images);
}

async function cmdImagesUpload(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const language = getStringFlag(flags, "lang", true)!;
  const imageType = getStringFlag(flags, "type", true)!;
  const filePath = getStringFlag(flags, "file", true)!;
  if (!fs.existsSync(filePath)) {
    throw new Error(`No existe el archivo de imagen: ${filePath}`);
  }

  const ext = path.extname(filePath).toLowerCase();
  const mimeType = ext === ".jpg" || ext === ".jpeg" ? "image/jpeg" : "image/png";

  const uploaded = await withEdit(publisher, true, async (editId) => {
    const res = await publisher.edits.images.upload({
      packageName: PACKAGE_NAME,
      editId,
      language,
      imageType,
      media: {
        mimeType,
        body: fs.createReadStream(filePath),
      },
    });
    return res.data;
  });
  printJson({ uploaded });
}

async function cmdImagesClear(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const language = getStringFlag(flags, "lang", true)!;
  const imageType = getStringFlag(flags, "type", true)!;

  const deleted = await withEdit(publisher, true, async (editId) => {
    const res = await publisher.edits.images.deleteall({
      packageName: PACKAGE_NAME,
      editId,
      language,
      imageType,
    });
    return res.data;
  });
  printJson({ deleted });
}

async function cmdUpload(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const filePath = getStringFlag(flags, "file", true)!;
  const trackRaw = getStringFlag(flags, "track") ?? "internal";
  const tracks = trackRaw
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
  if (tracks.length === 0) {
    throw new Error("Debe especificar al menos un track válido en --track.");
  }
  const status = getStringFlag(flags, "status") ?? "completed";
  const name = getStringFlag(flags, "name");
  const notesLang = getStringFlag(flags, "notes-lang") ?? "es-419";
  const notesText = getStringFlag(flags, "notes");
  const notesJsonPath = getStringFlag(flags, "notes-json");
  const fractionStr = getStringFlag(flags, "fraction");
  const dryRun = Boolean(flags["dry-run"]);

  if (!fs.existsSync(filePath)) {
    throw new Error(`No existe el archivo .aab: ${filePath}`);
  }

  let releaseNotes: androidpublisher_v3.Schema$LocalizedText[] | undefined;
  if (notesJsonPath) {
    if (!fs.existsSync(notesJsonPath)) {
      throw new Error(`No existe el archivo de notas JSON: ${notesJsonPath}`);
    }
    const parsed = JSON.parse(fs.readFileSync(notesJsonPath, "utf8"));
    if (!Array.isArray(parsed)) {
      throw new Error("El archivo --notes-json debe ser un arreglo de { language, text }.");
    }
    releaseNotes = parsed.map((entry: { language?: string; text?: string }) => {
      if (!entry.language || typeof entry.text !== "string") {
        throw new Error("Cada nota en --notes-json debe tener 'language' y 'text'.");
      }
      if (entry.text.length > 500) {
        throw new Error(
          `La nota para '${entry.language}' excede el límite de 500 caracteres de Google Play (${entry.text.length}).`
        );
      }
      return { language: entry.language, text: entry.text };
    });
  } else if (notesText) {
    if (notesText.length > 500) {
      throw new Error(
        `Las notas de versión exceden el límite de 500 caracteres de Google Play (${notesText.length}).`
      );
    }
    releaseNotes = [{ language: notesLang, text: notesText }];
  }

  const baseRelease: androidpublisher_v3.Schema$TrackRelease = {
    status,
    ...(name ? { name } : {}),
    ...(fractionStr ? { userFraction: Number(fractionStr) } : {}),
    ...(releaseNotes && releaseNotes.length > 0 ? { releaseNotes } : {}),
  };

  const result = await withEdit(publisher, !dryRun, async (editId) => {
    const uploadRes = await publisher.edits.bundles.upload({
      packageName: PACKAGE_NAME,
      editId,
      media: {
        mimeType: "application/octet-stream",
        body: fs.createReadStream(filePath),
      },
    });

    const versionCode = uploadRes.data.versionCode;
    if (!versionCode) {
      throw new Error("Google Play no devolvió versionCode al subir el bundle.");
    }

    const updatedTracks: androidpublisher_v3.Schema$Track[] = [];
    for (const track of tracks) {
      const releaseForTrack: androidpublisher_v3.Schema$TrackRelease = {
        ...baseRelease,
        versionCodes: [String(versionCode)],
        ...(track === "internal" && status === "inProgress"
          ? { status: "completed", userFraction: undefined }
          : {}),
      };

      const trackRes = await publisher.edits.tracks.update({
        packageName: PACKAGE_NAME,
        editId,
        track,
        requestBody: {
          track,
          releases: [releaseForTrack],
        },
      });
      updatedTracks.push(trackRes.data);
    }

    return {
      committed: !dryRun,
      bundle: uploadRes.data,
      tracks: updatedTracks,
    };
  });

  printJson(result);
}

async function cmdPromote(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const fromTrack = getStringFlag(flags, "from", true)!;
  const toTrack = getStringFlag(flags, "to", true)!;
  const status = getStringFlag(flags, "status") ?? "completed";
  const fractionStr = getStringFlag(flags, "fraction");
  const notesJsonPath = getStringFlag(flags, "notes-json");

  let customReleaseNotes: androidpublisher_v3.Schema$LocalizedText[] | undefined;
  if (notesJsonPath) {
    if (!fs.existsSync(notesJsonPath)) {
      throw new Error(`No existe el archivo de notas JSON: ${notesJsonPath}`);
    }
    const parsed = JSON.parse(fs.readFileSync(notesJsonPath, "utf8"));
    if (!Array.isArray(parsed)) {
      throw new Error("El archivo --notes-json debe ser un arreglo de { language, text }.");
    }
    customReleaseNotes = parsed.map((entry: { language?: string; text?: string }) => {
      if (!entry.language || typeof entry.text !== "string") {
        throw new Error("Cada nota en --notes-json debe tener 'language' y 'text'.");
      }
      if (entry.text.length > 500) {
        throw new Error(
          `Nota en '${entry.language}' supera los 500 caracteres (${entry.text.length}).`
        );
      }
      return { language: entry.language, text: entry.text };
    });
  }

  const result = await withEdit(publisher, true, async (editId) => {
    const srcRes = await publisher.edits.tracks.get({
      packageName: PACKAGE_NAME,
      editId,
      track: fromTrack,
    });
    const latest = srcRes.data.releases?.[0];
    if (!latest?.versionCodes?.length) {
      throw new Error(`No hay releases activos en el track '${fromTrack}'.`);
    }

    const promotedRelease: androidpublisher_v3.Schema$TrackRelease = {
      name: latest.name,
      versionCodes: latest.versionCodes,
      releaseNotes:
        customReleaseNotes && customReleaseNotes.length > 0
          ? customReleaseNotes
          : latest.releaseNotes,
      status,
      ...(fractionStr ? { userFraction: Number(fractionStr) } : {}),
    };

    const dstRes = await publisher.edits.tracks.update({
      packageName: PACKAGE_NAME,
      editId,
      track: toTrack,
      requestBody: {
        track: toTrack,
        releases: [promotedRelease],
      },
    });

    return { fromTrack, toTrack, track: dstRes.data };
  });

  printJson(result);
}

async function cmdRollout(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const track = getStringFlag(flags, "track", true)!;
  const status = getStringFlag(flags, "status", true)!;
  const fractionStr = getStringFlag(flags, "fraction");

  const result = await withEdit(publisher, true, async (editId) => {
    const current = await publisher.edits.tracks.get({
      packageName: PACKAGE_NAME,
      editId,
      track,
    });
    const releases = current.data.releases ?? [];
    if (!releases.length) {
      throw new Error(`No hay releases en el track '${track}'.`);
    }

    releases[0] = {
      ...releases[0],
      status,
      ...(status === "inProgress" && fractionStr
        ? { userFraction: Number(fractionStr) }
        : status === "completed"
          ? { userFraction: undefined }
          : {}),
    };

    const updated = await publisher.edits.tracks.update({
      packageName: PACKAGE_NAME,
      editId,
      track,
      requestBody: { track, releases },
    });

    return updated.data;
  });

  printJson(result);
}

async function cmdTesters(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const track = getStringFlag(flags, "track") ?? "internal";
  const testers = await withEdit(publisher, false, async (editId) => {
    const res = await publisher.edits.testers.get({
      packageName: PACKAGE_NAME,
      editId,
      track,
    });
    return res.data;
  });
  printJson({ track, ...testers });
}

async function cmdTestersSet(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const track = getStringFlag(flags, "track") ?? "internal";
  const groupsRaw = getStringFlag(flags, "groups", true)!;
  const googleGroups = groupsRaw
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);

  const updated = await withEdit(publisher, true, async (editId) => {
    const res = await publisher.edits.testers.update({
      packageName: PACKAGE_NAME,
      editId,
      track,
      requestBody: { googleGroups },
    });
    return res.data;
  });
  printJson({ track, updated });
}

async function cmdReviews(publisher: androidpublisher_v3.Androidpublisher) {
  const res = await publisher.reviews.list({
    packageName: PACKAGE_NAME,
  });
  printJson(res.data.reviews ?? []);
}

async function cmdReviewsReply(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const reviewId = getStringFlag(flags, "id", true)!;
  const replyText = getStringFlag(flags, "text", true)!;

  const res = await publisher.reviews.reply({
    packageName: PACKAGE_NAME,
    reviewId,
    requestBody: { replyText },
  });
  printJson(res.data);
}

async function cmdAudit(publisher: androidpublisher_v3.Androidpublisher) {
  const result = await withEdit(publisher, false, async (editId) => {
    const [detailsRes, tracksRes, listingsRes] = await Promise.all([
      publisher.edits.details.get({ packageName: PACKAGE_NAME, editId }),
      publisher.edits.tracks.list({ packageName: PACKAGE_NAME, editId }),
      publisher.edits.listings.list({ packageName: PACKAGE_NAME, editId }),
    ]);

    const listings = listingsRes.data.listings ?? [];
    const defaultLang =
      detailsRes.data.defaultLanguage || listings[0]?.language || "es-419";

    const imageTypes = [
      "icon",
      "featureGraphic",
      "phoneScreenshots",
      "sevenInchScreenshots",
      "tenInchScreenshots",
      "tvBanner",
      "tvScreenshots",
      "wearScreenshots",
    ];
    const images: Record<string, number> = {};
    for (const t of imageTypes) {
      const r = await publisher.edits.images
        .list({
          packageName: PACKAGE_NAME,
          editId,
          language: defaultLang,
          imageType: t,
        })
        .catch(() => null);
      if (r) images[t] = r.data.images?.length ?? 0;
    }

    const testers: Record<string, unknown> = {};
    for (const track of ["internal", "alpha", "beta"]) {
      try {
        const r = await publisher.edits.testers.get({
          packageName: PACKAGE_NAME,
          editId,
          track,
        });
        testers[track] = r.data;
      } catch (e: any) {
        testers[track] = { error: e?.response?.data?.error?.message || e.message };
      }
    }

    const countries: Record<string, unknown> = {};
    for (const track of ["internal", "alpha", "beta", "production"]) {
      try {
        const r = await publisher.edits.countryavailability.get({
          packageName: PACKAGE_NAME,
          editId,
          track,
        });
        countries[track] = {
          restOfWorld: r.data.restOfWorld ?? false,
          countriesCount: r.data.countries?.length ?? 0,
        };
      } catch (e: any) {
        countries[track] = { error: e?.response?.data?.error?.message || e.message };
      }
    }

    let validateStatus: unknown = "ok";
    try {
      await publisher.edits.validate({ packageName: PACKAGE_NAME, editId });
    } catch (e: any) {
      validateStatus = e?.response?.data?.error || e.message;
    }

    return {
      packageName: PACKAGE_NAME,
      defaultLang,
      details: detailsRes.data,
      tracks: tracksRes.data.tracks ?? [],
      images,
      testers,
      countries,
      validateStatus,
    };
  });

  printJson(result);
}

async function cmdNextVersionCode(
  publisher: androidpublisher_v3.Androidpublisher,
  flags: Record<string, string | boolean>
) {
  const minRaw = getStringFlag(flags, "min");
  const minCode = minRaw ? Number(minRaw) : 0;
  const plain = Boolean(flags["plain"]);

  const bundles = await withEdit(publisher, false, async (editId) => {
    const res = await publisher.edits.bundles.list({
      packageName: PACKAGE_NAME,
      editId,
    });
    return res.data.bundles ?? [];
  });

  const maxPlayCode = bundles.reduce(
    (max, b) => Math.max(max, Number(b.versionCode ?? 0)),
    0
  );
  const currentMax = Math.max(maxPlayCode, Number.isFinite(minCode) ? minCode : 0);
  const nextVersionCode = currentMax + 1;

  if (plain) {
    console.log(String(nextVersionCode));
  } else {
    printJson({
      maxPlayCode,
      minCode,
      nextVersionCode,
    });
  }
}

async function cmdMonetize(publisher: androidpublisher_v3.Androidpublisher) {
  const [inappRes, subsRes] = await Promise.all([
    publisher.inappproducts
      .list({ packageName: PACKAGE_NAME })
      .then((r) => r.data.inappproduct ?? [])
      .catch((e) => ({ error: e.message })),
    publisher.monetization.subscriptions
      .list({ packageName: PACKAGE_NAME })
      .then((r) => r.data.subscriptions ?? [])
      .catch((e) => ({ error: e.message })),
  ]);

  printJson({ inAppProducts: inappRes, subscriptions: subsRes });
}

function printHelp() {
  console.log(`
Kinety Google Play Console CLI (${PACKAGE_NAME})

Comandos:
  status                         Resumen general (detalles, tracks, fichas, bundles)
  tracks                         Lista todos los tracks y releases
  details                        Muestra detalles de contacto e idioma por defecto
  details:set                    Actualiza detalles (--email --phone --website --default-lang)
  listings                       Muestra fichas de tienda en todos los idiomas
  listings:set                   Actualiza ficha (--lang --title --short --full|--full-file --video)
  images                         Lista imágenes (--lang --type)
  images:upload                  Sube una imagen (--lang --type --file)
  images:clear                   Borra imágenes de un tipo (--lang --type)
  upload                         Sube un .aab (--file --track --status --fraction --name --notes-lang --notes --notes-json --dry-run)
  next-version-code              Devuelve el siguiente versionCode secuencial (--min --plain)
  promote                        Promueve release (--from --to --status --fraction)
  rollout                        Actualiza rollout (--track --status --fraction)
  testers                        Ver testers de un track (--track)
  testers:set                    Configura Google Groups de testers (--track --groups)
  reviews                        Lista reseñas recientes
  reviews:reply                  Responde una reseña (--id --text)
  monetize                       Lista productos in-app y suscripciones
`);
}

async function main() {
  const { command, flags } = parseArgs(process.argv.slice(2));
  if (command === "help" || flags.help) {
    printHelp();
    return;
  }

  const publisher = createPublisher();

  switch (command) {
    case "status":
      await cmdStatus(publisher);
      break;
    case "audit":
      await cmdAudit(publisher);
      break;
    case "tracks":
      await cmdTracks(publisher);
      break;
    case "details":
      await cmdDetails(publisher);
      break;
    case "details:set":
      await cmdDetailsSet(publisher, flags);
      break;
    case "listings":
      await cmdListings(publisher);
      break;
    case "listings:set":
      await cmdListingsSet(publisher, flags);
      break;
    case "images":
      await cmdImages(publisher, flags);
      break;
    case "images:upload":
      await cmdImagesUpload(publisher, flags);
      break;
    case "images:clear":
      await cmdImagesClear(publisher, flags);
      break;
    case "upload":
      await cmdUpload(publisher, flags);
      break;
    case "next-version-code":
      await cmdNextVersionCode(publisher, flags);
      break;
    case "promote":
      await cmdPromote(publisher, flags);
      break;
    case "rollout":
      await cmdRollout(publisher, flags);
      break;
    case "testers":
      await cmdTesters(publisher, flags);
      break;
    case "testers:set":
      await cmdTestersSet(publisher, flags);
      break;
    case "reviews":
      await cmdReviews(publisher);
      break;
    case "reviews:reply":
      await cmdReviewsReply(publisher, flags);
      break;
    case "monetize":
      await cmdMonetize(publisher);
      break;
    default:
      console.error(`Comando desconocido: ${command}`);
      printHelp();
      process.exit(1);
  }
}

main().catch((err) => {
  const message =
    err?.response?.data?.error?.message || err?.message || String(err);
  console.error("Error:", message);
  if (err?.response?.data?.error) {
    console.error(JSON.stringify(err.response.data.error, null, 2));
  }
  process.exit(1);
});

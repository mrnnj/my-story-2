import { initializeApp } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getFirestore,
  collection,
  query,
  where,
  getDocs
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";
import { firebaseConfig, FIRESTORE_DATABASE_ID } from "./firebase-config.js";

const CATEGORIES = [
  { key: "ALL", label: "All" },
  { key: "GAMING", label: "Gaming" },
  { key: "MUSIC", label: "Music" },
  { key: "MUSICALS_THEATRE", label: "Theatre" },
  { key: "BOOKS_READING", label: "Books" },
  { key: "FILM_TV", label: "Film & TV" },
  { key: "PERSONAL_LIFE", label: "Personal" },
  { key: "REFLECTION_PHILOSOPHY", label: "Reflection" },
  { key: "QUICKFIRE_FUN", label: "Quickfire" }
];

const CATEGORY_LABELS = Object.fromEntries(CATEGORIES.map((c) => [c.key, c.label]));

const state = {
  db: null,
  stories: [],
  search: "",
  category: "ALL",
  mode: "question",
  activeQuestionId: null
};

const setupBanner = document.getElementById("setup-banner");
const searchInput = document.getElementById("search-input");
const modeQuestionBtn = document.getElementById("mode-question");
const modeLatestBtn = document.getElementById("mode-latest");
const categoryChipsEl = document.getElementById("category-chips");
const statusEl = document.getElementById("wall-status");
const gridEl = document.getElementById("wall-grid");
const dialogEl = document.getElementById("question-dialog");
const dialogCategoryEl = document.getElementById("dialog-category-badge");
const dialogCountEl = document.getElementById("dialog-count");
const dialogQuestionEl = document.getElementById("dialog-question-title");
const dialogResponsesEl = document.getElementById("dialog-responses");
const copyLinkBtn = document.getElementById("copy-link-btn");
const closeDialogBtn = document.getElementById("close-dialog-btn");
const toastEl = document.getElementById("toast");

let toastTimer = null;

function showToast(message) {
  toastEl.textContent = message;
  toastEl.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => {
    toastEl.classList.add("hidden");
  }, 2400);
}

function setStatus(message) {
  if (!message) {
    statusEl.classList.add("hidden");
    statusEl.textContent = "";
  } else {
    statusEl.textContent = message;
    statusEl.classList.remove("hidden");
  }
}

function formatDate(timestamp) {
  if (!timestamp) return "Recently";
  const date = typeof timestamp.toDate === "function" ? timestamp.toDate() : new Date(timestamp);
  if (Number.isNaN(date.getTime())) return "Recently";
  return date.toLocaleDateString(undefined, {
    year: "numeric",
    month: "short",
    day: "numeric"
  });
}

function toSeconds(timestamp) {
  if (!timestamp) return 0;
  if (typeof timestamp.seconds === "number") return timestamp.seconds;
  if (typeof timestamp.toMillis === "function") return timestamp.toMillis() / 1000;
  return 0;
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined && text !== null) node.textContent = String(text);
  return node;
}

function getSharedMedia(story) {
  if (!story || !Array.isArray(story.mediaUrls)) return [];
  const types = Array.isArray(story.mediaTypes) ? story.mediaTypes : [];
  const items = [];
  for (let i = 0; i < story.mediaUrls.length; i += 1) {
    const url = story.mediaUrls[i];
    if (typeof url !== "string" || !url.startsWith("https://")) continue;
    const rawType = typeof types[i] === "string" ? types[i].toUpperCase() : "IMAGE";
    items.push({ url, isVideo: rawType === "VIDEO" });
  }
  return items;
}

function formatMediaCount(items) {
  const photos = items.filter((item) => !item.isVideo).length;
  const videos = items.filter((item) => item.isVideo).length;
  const parts = [];
  if (photos > 0) parts.push(photos === 1 ? "1 photo" : `${photos} photos`);
  if (videos > 0) parts.push(videos === 1 ? "1 video" : `${videos} videos`);
  return parts.join(", ");
}

function renderSharedMedia(story, parentEl) {
  const items = getSharedMedia(story);
  if (items.length === 0) return;

  const strip = el("div", "media-strip");
  strip.setAttribute("aria-label", `Shared media (${formatMediaCount(items)})`);

  for (const item of items) {
    if (item.isVideo) {
      const video = el("video", "media-video");
      video.controls = true;
      video.preload = "metadata";
      video.src = item.url;
      video.setAttribute("aria-label", "Shared story video");
      strip.appendChild(video);
    } else {
      const link = el("a", "media-link");
      link.href = item.url;
      link.target = "_blank";
      link.rel = "noopener noreferrer";
      link.setAttribute("aria-label", "Open shared photo in a new tab");

      const img = el("img", "media-thumb");
      img.src = item.url;
      img.alt = "Shared story photo";
      img.loading = "lazy";
      link.appendChild(img);
      strip.appendChild(link);
    }
  }

  parentEl.appendChild(strip);
}

function renderCategoryChips() {
  categoryChipsEl.replaceChildren();
  for (const cat of CATEGORIES) {
    const btn = el("button", cat.key === state.category ? "chip active" : "chip", cat.label);
    btn.type = "button";
    btn.setAttribute("aria-pressed", String(cat.key === state.category));
    btn.addEventListener("click", () => {
      state.category = cat.key;
      renderCategoryChips();
      renderWall();
    });
    categoryChipsEl.appendChild(btn);
  }
}

function getFilteredStories() {
  const q = state.search.trim().toLowerCase();
  return state.stories.filter((story) => {
    const matchesCat = state.category === "ALL" || story.category === state.category;
    const matchesQuery =
      !q ||
      (story.questionText || "").toLowerCase().includes(q) ||
      (story.title || "").toLowerCase().includes(q) ||
      (story.body || "").toLowerCase().includes(q) ||
      (story.authorDisplayName || "").toLowerCase().includes(q);
    return matchesCat && matchesQuery;
  });
}

function groupByQuestion(stories) {
  const map = new Map();
  for (const story of stories) {
    const qid = story.questionId || "unknown";
    if (!map.has(qid)) {
      map.set(qid, {
        questionId: qid,
        questionText: story.questionText || "",
        category: story.category || "PERSONAL_LIFE",
        responses: []
      });
    }
    map.get(qid).responses.push(story);
  }

  return Array.from(map.values())
    .map((group) => {
      group.responses.sort((a, b) => toSeconds(b.createdAt) - toSeconds(a.createdAt));
      return group;
    })
    .sort((a, b) => {
      const diff = b.responses.length - a.responses.length;
      if (diff !== 0) return diff;
      return toSeconds(b.responses[0]?.createdAt) - toSeconds(a.responses[0]?.createdAt);
    });
}

function renderWall() {
  gridEl.replaceChildren();
  const filtered = getFilteredStories();

  if (state.stories.length === 0) {
    if (!setupBanner.classList.contains("hidden")) {
      setStatus("");
    } else {
      setStatus(
        "The Sharing Wall is quiet right now. When someone chooses to publish a story from My Story, it will appear here."
      );
    }
    return;
  }

  if (filtered.length === 0) {
    setStatus("No stories match your current search or category filter.");
    return;
  }

  setStatus("");

  if (state.mode === "question") {
    const groups = groupByQuestion(filtered);
    for (const group of groups) {
      const latest = group.responses[0];
      const count = group.responses.length;
      const card = el("button", "wall-card");
      card.type = "button";
      card.addEventListener("click", () => openQuestionModal(group));

      const top = el("div", "card-top");
      top.appendChild(el("span", "category-badge", CATEGORY_LABELS[group.category] || "Story"));
      top.appendChild(el("span", "count-pill", count === 1 ? "1 voice" : `${count} voices`));
      card.appendChild(top);

      card.appendChild(el("h3", "card-question", `“${group.questionText}”`));

      const excerpt = el("div", "card-excerpt");
      excerpt.appendChild(el("p", "", latest.body || ""));
      excerpt.appendChild(
        el(
          "span",
          "card-meta",
          `— ${latest.authorDisplayName || "Anonymous Storyteller"} · ${formatDate(latest.createdAt)}`
        )
      );
      card.appendChild(excerpt);

      const groupMedia = group.responses.flatMap((r) => getSharedMedia(r));
      const footer = el("div", "card-footer");
      footer.appendChild(
        groupMedia.length > 0
          ? el("span", "media-pill", formatMediaCount(groupMedia))
          : el("span", "")
      );
      footer.appendChild(el("span", "", count === 1 ? "Read story →" : `Read all ${count} voices →`));
      card.appendChild(footer);

      gridEl.appendChild(card);
    }
  } else {
    for (const story of filtered) {
      const card = el("button", "wall-card");
      card.type = "button";
      card.addEventListener("click", () => {
        const group = {
          questionId: story.questionId,
          questionText: story.questionText,
          category: story.category,
          responses: state.stories
            .filter((s) => s.questionId === story.questionId)
            .sort((a, b) => toSeconds(b.createdAt) - toSeconds(a.createdAt))
        };
        openQuestionModal(group);
      });

      const top = el("div", "card-top");
      top.appendChild(el("span", "category-badge", CATEGORY_LABELS[story.category] || "Story"));
      top.appendChild(el("span", "card-meta", story.authorDisplayName || "Anonymous Storyteller"));
      card.appendChild(top);

      if (story.title) {
        card.appendChild(el("h3", "card-story-title", story.title));
      }
      card.appendChild(el("p", "card-meta", `“${story.questionText || ""}”`));

      const excerpt = el("div", "card-excerpt");
      excerpt.appendChild(el("p", "", story.body || ""));
      card.appendChild(excerpt);

      const storyMedia = getSharedMedia(story);
      const footer = el("div", "card-footer");
      const leftMeta = el("span", "card-meta", formatDate(story.createdAt));
      if (storyMedia.length > 0) {
        const metaWrap = el("span", "card-footer-meta");
        metaWrap.appendChild(leftMeta);
        metaWrap.appendChild(el("span", "media-pill", formatMediaCount(storyMedia)));
        footer.appendChild(metaWrap);
      } else {
        footer.appendChild(leftMeta);
      }
      footer.appendChild(
        el("span", "", story.commentPolicy === "ANYONE" ? "Reader notes open" : "Read story →")
      );
      card.appendChild(footer);

      gridEl.appendChild(card);
    }
  }
}

async function loadCommentsForStory(storyId, containerEl) {
  if (!state.db || !storyId) return;
  try {
    const q = query(
      collection(state.db, "public_stories", storyId, "comments"),
      where("visibility", "==", "PUBLIC")
    );
    const snap = await getDocs(q);
    const comments = snap.docs
      .map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => toSeconds(a.createdAt) - toSeconds(b.createdAt));

    if (comments.length === 0) return;

    const section = el("div", "comments-section");
    section.appendChild(el("div", "card-meta", `Reader Notes (${comments.length})`));
    for (const c of comments) {
      const item = el("div", "comment-item");
      item.appendChild(el("div", "comment-author", c.authorDisplayName || "Reader"));
      item.appendChild(el("div", "", c.body || ""));
      section.appendChild(item);
    }
    containerEl.appendChild(section);
  } catch (err) {
    console.warn("Unable to load reader notes:", err);
  }
}

function openQuestionModal(group) {
  state.activeQuestionId = group.questionId;
  dialogCategoryEl.textContent = CATEGORY_LABELS[group.category] || "Story";
  const count = group.responses.length;
  dialogCountEl.textContent = count === 1 ? "1 voice" : `${count} voices`;
  dialogQuestionEl.textContent = `“${group.questionText}”`;
  dialogResponsesEl.replaceChildren();

  const url = new URL(window.location.href);
  url.searchParams.set("question", group.questionId);
  window.history.replaceState({}, "", url);

  for (const story of group.responses) {
    const card = el("article", "response-card");

    const metaRow = el("div", "card-top");
    metaRow.appendChild(
      el("span", "response-author", story.authorDisplayName || "Anonymous Storyteller")
    );
    const metaText = story.mood
      ? `${formatDate(story.createdAt)} · ${story.mood}`
      : formatDate(story.createdAt);
    metaRow.appendChild(el("span", "card-meta", metaText));
    card.appendChild(metaRow);

    if (story.title) {
      card.appendChild(el("h3", "response-title", story.title));
    }

    card.appendChild(el("p", "response-body", story.body || ""));
    renderSharedMedia(story, card);
    dialogResponsesEl.appendChild(card);

    loadCommentsForStory(story.id, card);
  }

  if (typeof dialogEl.showModal === "function") {
    dialogEl.showModal();
  } else {
    dialogEl.setAttribute("open", "true");
  }
}

function closeQuestionModal() {
  state.activeQuestionId = null;
  const url = new URL(window.location.href);
  url.searchParams.delete("question");
  window.history.replaceState({}, "", url);
  if (dialogEl.open) {
    dialogEl.close();
  } else {
    dialogEl.removeAttribute("open");
  }
}

function setMode(mode) {
  state.mode = mode;
  const isQuestion = mode === "question";
  modeQuestionBtn.classList.toggle("active", isQuestion);
  modeQuestionBtn.setAttribute("aria-pressed", String(isQuestion));
  modeLatestBtn.classList.toggle("active", !isQuestion);
  modeLatestBtn.setAttribute("aria-pressed", String(!isQuestion));
  renderWall();
}

async function init() {
  renderCategoryChips();

  searchInput.addEventListener("input", (e) => {
    state.search = e.target.value || "";
    renderWall();
  });

  modeQuestionBtn.addEventListener("click", () => setMode("question"));
  modeLatestBtn.addEventListener("click", () => setMode("latest"));
  closeDialogBtn.addEventListener("click", closeQuestionModal);
  dialogEl.addEventListener("click", (e) => {
    if (e.target === dialogEl) closeQuestionModal();
  });

  copyLinkBtn.addEventListener("click", async () => {
    try {
      await navigator.clipboard.writeText(window.location.href);
      showToast("Shareable link copied.");
    } catch {
      showToast("Copy the link from your browser address bar.");
    }
  });

  if (!firebaseConfig.apiKey || !firebaseConfig.appId) {
    setupBanner.classList.remove("hidden");
    return;
  }

  setStatus("Loading shared stories...");
  try {
    const app = initializeApp(firebaseConfig);
    state.db = getFirestore(app, FIRESTORE_DATABASE_ID);

    // Strictly matches firestore.rules: resource.data.visibility == 'PUBLIC'
    const q = query(
      collection(state.db, "public_stories"),
      where("visibility", "==", "PUBLIC")
    );
    const snap = await getDocs(q);
    state.stories = snap.docs
      .map((doc) => ({ id: doc.id, ...doc.data() }))
      .sort((a, b) => toSeconds(b.createdAt) - toSeconds(a.createdAt));

    renderWall();

    const deepLinkQ = new URLSearchParams(window.location.search).get("question");
    if (deepLinkQ) {
      const group = groupByQuestion(state.stories).find((g) => g.questionId === deepLinkQ);
      if (group) openQuestionModal(group);
    }
  } catch (err) {
    console.error("Failed to load Sharing Wall:", err);
    setStatus("Unable to load shared stories right now. Please try again later.");
  }
}

init();

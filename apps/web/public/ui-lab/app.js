const concepts = [...document.querySelectorAll("[data-concept]")]
const switchButtons = [...document.querySelectorAll(".switcher-button")]
const validConcepts = new Set(concepts.map((concept) => concept.dataset.concept))

const labels = {
  studio: "画布",
  ledger: "台账",
  nightops: "夜航",
  atlas: "库图",
  tiles: "色块",
}

function renderIcons() {
  if (window.lucide) {
    window.lucide.createIcons({
      attrs: { "stroke-width": 1.8 },
    })
  }
}

function showConcept(name, updateUrl = true) {
  const target = validConcepts.has(name) ? name : "studio"

  concepts.forEach((concept) => {
    concept.hidden = concept.dataset.concept !== target
  })

  switchButtons.forEach((button) => {
    const active = button.dataset.target === target
    button.classList.toggle("is-active", active)
    button.setAttribute("aria-pressed", String(active))
  })

  document.title = `FlowNex UI · ${labels[target]}方案`

  if (updateUrl && window.location.hash !== `#${target}`) {
    window.history.replaceState(null, "", `#${target}`)
  }

  window.scrollTo({ top: 0, behavior: "instant" })
  renderIcons()
}

switchButtons.forEach((button) => {
  button.addEventListener("click", () => showConcept(button.dataset.target))
})

document.addEventListener("keydown", (event) => {
  if (event.target instanceof HTMLInputElement) return

  const shortcuts = ["studio", "ledger", "nightops", "atlas", "tiles"]
  const index = Number(event.key) - 1
  if (index >= 0 && index < shortcuts.length) {
    showConcept(shortcuts[index])
  }
})

window.addEventListener("hashchange", () => {
  showConcept(window.location.hash.slice(1), false)
})

const clock = document.querySelector("#nightClock")
if (clock) {
  const tick = () => {
    clock.textContent = new Intl.DateTimeFormat("zh-CN", {
      hour: "2-digit",
      minute: "2-digit",
      second: "2-digit",
      hour12: false,
    }).format(new Date())
  }

  tick()
  window.setInterval(tick, 1000)
}

showConcept(window.location.hash.slice(1) || "studio", false)

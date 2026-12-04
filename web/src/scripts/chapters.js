for (const explorer of document.querySelectorAll("[data-explorer]")) {
  const menu = explorer.querySelector("[data-chapters]");
  const tabs = Array.from(menu.querySelectorAll("button"));
  const panels = Array.from(explorer.querySelectorAll("[data-chapter]"));

  let selected;

  function select(index, focus = false) {
    tabs.forEach((tab, position) => {
      const current = position === index;
      tab.setAttribute("aria-selected", String(current));
      tab.tabIndex = current ? 0 : -1;
      panels[position].hidden = !current;
      panels[position].inert = !current;
      panels[position].toggleAttribute("data-entered", current && selected !== undefined && selected !== index);
    });
    selected = index;
    explorer.dispatchEvent(new Event("chapterchange"));
    if (focus) tabs[index].focus();
  }

  menu.setAttribute("role", "tablist");
  tabs.forEach((tab, index) => {
    tab.setAttribute("role", "tab");
    panels[index].setAttribute("role", "tabpanel");
    panels[index].setAttribute("aria-labelledby", tab.id);
    panels[index].tabIndex = 0;
    tab.addEventListener("click", () => select(index));
    tab.addEventListener("keydown", (event) => {
      const next = {
        ArrowLeft: (index + tabs.length - 1) % tabs.length,
        ArrowRight: (index + 1) % tabs.length,
        Home: 0,
        End: tabs.length - 1,
      }[event.key];
      if (next === undefined) return;
      event.preventDefault();
      select(next, true);
    });
  });
  select(0);
  explorer.setAttribute("data-enhanced", "");
  menu.hidden = false;
}

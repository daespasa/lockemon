const motion = matchMedia("(prefers-reduced-motion: reduce)");

if (!motion.matches && "IntersectionObserver" in window) {
  const observer = new IntersectionObserver((entries) => {
    for (const { target, isIntersecting } of entries) {
      if (!isIntersecting) continue;
      observer.unobserve(target);
      target.closest(".steps li")?.setAttribute("data-visited", "");
      if (motion.matches) continue;

      const visual = target.querySelector("[aria-hidden]");
      if (!visual) continue;
      const letters = Array.from(visual.textContent);
      const duration = Math.min(letters.length * 22, 1300);
      const start = performance.now();

      function write(now) {
        const progress = motion.matches ? 1 : Math.min((now - start) / duration, 1);
        visual.textContent = letters.slice(0, Math.ceil(letters.length * progress)).join("");
        if (progress < 1) requestAnimationFrame(write);
      }
      requestAnimationFrame(write);
    }
  }, { threshold: 0.6 });

  document.querySelectorAll("[data-type]").forEach((element) => observer.observe(element));
}

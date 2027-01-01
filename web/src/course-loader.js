(() => {
  let load;
  const courseUrl = '__COURSE_URL__';
  const worker = ['http:','https:'].includes(location.protocol) ? navigator.serviceWorker : null;

  function waitForCourseCache() {
    if(!worker || worker.controller) return Promise.resolve();
    // A learner can choose Japanese before the first shell worker takes control.
    return new Promise(resolve => {
      const timer = setTimeout(finish,1500);
      function finish() {
        clearTimeout(timer);
        worker.removeEventListener('controllerchange',finish);
        resolve();
      }
      worker.addEventListener('controllerchange',finish,{once:true});
    });
  }
  window.RIOpenBundledJapanese = () => {
    if (load) return load;
    load = waitForCourseCache().then(() => new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = courseUrl;
      const needsOfflineSave = worker && !worker.controller;
      script.onload = () => {
        try {
          if (!window.RI_BOOK?.sentences?.length || !window.RI_PAPERS || !window.RI_WORDS) {
            throw new Error('Japanese course data is incomplete.');
          }
          window.openJapanese(window);
          if(needsOfflineSave) {
            const save = () => fetch(courseUrl).catch(() => {});
            if(worker.controller) save();
            else worker.addEventListener('controllerchange',save,{once:true});
          }
          resolve();
        } catch (error) {
          script.remove();
          reject(error);
        }
      };
      script.onerror = () => {
        script.remove();
        reject(new Error('Could not load the Japanese course. Please try again.'));
      };
      document.head.append(script);
    })).catch(error => {
      load = undefined;
      throw error;
    });
    return load;
  };
})();

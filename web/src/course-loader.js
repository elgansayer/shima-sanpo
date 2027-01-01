(() => {
  let load;
  window.RIOpenBundledJapanese = () => {
    if (load) return load;
    load = new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = '__COURSE_URL__';
      script.onload = () => {
        try {
          if (!window.RI_BOOK?.sentences?.length || !window.RI_PAPERS || !window.RI_WORDS) {
            throw new Error('Japanese course data is incomplete.');
          }
          window.openJapanese(window);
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
    }).catch(error => {
      load = undefined;
      throw error;
    });
    return load;
  };
})();

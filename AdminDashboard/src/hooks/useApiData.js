import { useEffect, useState } from 'react';
import { api } from '../services/api';

export default function useApiData(path, deps = []) {
  const [state, setState] = useState({ data: null, error: '', loading: true });
  const [tick, setTick] = useState(0);

  useEffect(() => {
    let ignore = false;
    setState((current) => ({ ...current, loading: true, error: '' }));

    api(path)
      .then((data) => !ignore && setState({ data, error: '', loading: false }))
      .catch((error) => !ignore && setState({ data: null, error: error.message, loading: false }));

    return () => {
      ignore = true;
    };
  }, [path, tick, ...deps]);

  return {
    ...state,
    refresh: () => setTick((value) => value + 1)
  };
}

package main

import (
	"flag"
	"fmt"
	"io"
	"net/http"
	"os"
	"sort"
	"strings"
	"sync"
	"time"
)

type headerFlag map[string]string

func (h headerFlag) String() string { return fmt.Sprintf("%v", map[string]string(h)) }
func (h headerFlag) Set(v string) error {
	parts := strings.SplitN(v, ":", 2)
	if len(parts) != 2 {
		return fmt.Errorf("invalid header %q, expected Name:Value", v)
	}
	h[strings.TrimSpace(parts[0])] = strings.TrimSpace(parts[1])
	return nil
}

func main() {
	url := flag.String("url", "http://127.0.0.1:8080/users/1", "target URL")
	concurrency := flag.Int("c", 16, "concurrent workers")
	duration := flag.Int("d", 10, "measurement duration in seconds")
	warmup := flag.Int("warmup", 3, "warmup duration in seconds")
	method := flag.String("method", "GET", "HTTP method")
	body := flag.String("body", "", "request body")
	bodyFile := flag.String("body-file", "", "path to a file used as the request body")
	headers := headerFlag{}
	flag.Var(headers, "H", "header Name:Value (repeatable)")
	flag.Parse()

	payload := *body
	if *bodyFile != "" {
		data, err := os.ReadFile(*bodyFile)
		if err != nil {
			fmt.Fprintf(os.Stderr, "cannot read body file: %v\n", err)
			os.Exit(1)
		}
		payload = string(data)
	}

	client := &http.Client{
		Transport: &http.Transport{
			MaxIdleConns:        *concurrency * 2,
			MaxIdleConnsPerHost: *concurrency,
			MaxConnsPerHost:     *concurrency,
			IdleConnTimeout:     60 * time.Second,
		},
		Timeout: 15 * time.Second,
	}

	run := func(secs int, collect bool) ([]float64, int, int, int64, int) {
		var wg sync.WaitGroup
		results := make([][]float64, *concurrency)
		errs := make([]int, *concurrency)
		statusBad := make([]int, *concurrency)
		status503 := make([]int, *concurrency)
		bytesTotal := make([]int64, *concurrency)
		deadline := time.Now().Add(time.Duration(secs) * time.Second)

		for w := 0; w < *concurrency; w++ {
			wg.Add(1)
			go func(idx int) {
				defer wg.Done()
				var lat []float64
				if collect {
					lat = make([]float64, 0, 2048)
				}
				for time.Now().Before(deadline) {
					var r io.Reader
					if payload != "" {
						r = strings.NewReader(payload)
					}
					req, err := http.NewRequest(*method, *url, r)
					if err != nil {
						errs[idx]++
						continue
					}
					for k, v := range headers {
						req.Header.Set(k, v)
					}
					start := time.Now()
					resp, err := client.Do(req)
					elapsed := float64(time.Since(start).Microseconds()) / 1000.0
					if err != nil {
						errs[idx]++
						continue
					}
					n, _ := io.Copy(io.Discard, resp.Body)
					resp.Body.Close()
					if collect {
						lat = append(lat, elapsed)
					}
					bytesTotal[idx] += n
					if resp.StatusCode < 200 || resp.StatusCode >= 300 {
						statusBad[idx]++
					}
					if resp.StatusCode == http.StatusServiceUnavailable {
						status503[idx]++
					}
				}
				results[idx] = lat
			}(w)
		}
		wg.Wait()
		var all []float64
		var errTotal, badTotal, rejected503 int
		var bytesSum int64
		for i := range results {
			all = append(all, results[i]...)
			errTotal += errs[i]
			badTotal += statusBad[i]
			rejected503 += status503[i]
			bytesSum += bytesTotal[i]
		}
		return all, errTotal, badTotal, bytesSum, rejected503
	}

	if *warmup > 0 {
		run(*warmup, false)
	}
	start := time.Now()
	lats, errTotal, badTotal, bytesSum, rejected503 := run(*duration, true)
	actual := time.Since(start).Seconds()
	sort.Float64s(lats)
	n := len(lats)
	if n == 0 {
		fmt.Printf("RESULT c=%d reqs=0 errors=%d bad_status=%d status_503=%d\n",
			*concurrency, errTotal, badTotal, rejected503)
		return
	}
	pct := func(p float64) float64 {
		idx := int(float64(n-1) * p)
		return lats[idx]
	}
	var sum float64
	for _, v := range lats {
		sum += v
	}
	fmt.Printf("RESULT c=%d dur=%.2fs reqs=%d qps=%.1f errors=%d bad_status=%d bytes=%d throughput=%.2fMB/s avg=%.2fms p50=%.2fms p90=%.2fms p95=%.2fms p99=%.2fms max=%.2fms status_503=%d\n",
		*concurrency, actual, n, float64(n)/actual, errTotal, badTotal, bytesSum,
		float64(bytesSum)/actual/1024/1024, sum/float64(n), pct(0.50), pct(0.90), pct(0.95), pct(0.99), lats[n-1], rejected503)
}

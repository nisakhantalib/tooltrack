// Column chart of certificates falling due per month, drawn with D3. Data comes from the JSON block the PHP page prints.
(function () {
  const el = document.getElementById('chart');
  if (!el || typeof d3 === 'undefined') return;
  const data = JSON.parse(document.getElementById('chart-data').textContent);
  if (data.length === 0) return;

  const width = 620, height = 230, top = 22, bottom = 30, side = 10;
  const x = d3.scaleBand().domain(data.map(d => d.label)).range([side, width - side]).padding(0.38);
  const y = d3.scaleLinear().domain([0, Math.max(1, d3.max(data, d => d.count))]).range([height - bottom, top]);

  const svg = d3.select(el).append('svg').attr('viewBox', `0 0 ${width} ${height}`);
  svg.append('line').attr('x1', side).attr('x2', width - side).attr('y1', height - bottom).attr('y2', height - bottom).attr('stroke', '#dde3ec');

  const col = svg.selectAll('g.col').data(data).join('g').attr('class', 'col');
  col.append('rect')
    .attr('x', d => x(d.label)).attr('width', x.bandwidth())
    .attr('y', d => y(d.count)).attr('height', d => Math.max(1, y(0) - y(d.count)))
    .attr('rx', 4).attr('fill', d => d.overdue ? '#b42318' : '#1d5fa8')
    .append('title').text(d => `${d.label}: ${d.count} certificate${d.count === 1 ? '' : 's'}`);
  col.append('text').attr('class', 'bar-value').attr('text-anchor', 'middle')
    .attr('x', d => x(d.label) + x.bandwidth() / 2).attr('y', d => y(d.count) - 6).text(d => d.count);
  col.append('text').attr('class', 'bar-label').attr('text-anchor', 'middle')
    .attr('x', d => x(d.label) + x.bandwidth() / 2).attr('y', height - 10).text(d => d.label);
})();

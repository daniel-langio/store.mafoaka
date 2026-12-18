-- A description that ends with a "Source: http..." line gives that URL to source_url and loses the line.
update product
set source_url = substring(description from E'\n\nSource: (https?://\\S+)\\s*$'),
    description = nullif(regexp_replace(description, E'\\s*\n\nSource: https?://\\S+\\s*$', ''), '')
where source_url is null
  and description ~ E'\n\nSource: https?://\\S+\\s*$'
  and length(substring(description from E'\n\nSource: (https?://\\S+)\\s*$')) <= 2048;
